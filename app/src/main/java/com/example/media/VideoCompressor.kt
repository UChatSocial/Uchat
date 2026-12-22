package com.example.media

import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

private const val COMPRESS_TAG = "VideoCompressor"
private const val MIN_COMPRESS_SIZE_BYTES = 1_500_000L
private const val MAX_OUTPUT_LONG_SIDE = 1280
private const val BASE_720P_BITRATE = 2_100_000 // Gentle storage saving (~30-50% smaller, crisp HD)
private const val MIN_VIDEO_BITRATE = 600_000
private const val MAX_VIDEO_BITRATE = 2_400_000
private const val TIMEOUT_US = 10_000L

/**
 * Hardware-accelerated on-device gentle MP4/H.264 video compressor using MediaCodec + EGL14 surface pipeline.
 * Copies the audio track without re-encoding for speed and zero quality loss.
 * Always falls back gracefully to the original file if a device codec rejects the format or if compression
 * wouldn't meaningfully shrink the file.
 */
object VideoCompressor {

    suspend fun compressForUpload(
        sourceFile: File,
        destFile: File,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() < MIN_COMPRESS_SIZE_BYTES) {
            return@withContext sourceFile
        }
        val origSize = sourceFile.length()
        val info = readBasicInfo(sourceFile) ?: return@withContext sourceFile
        if (info.width <= 0 || info.height <= 0 || info.durationUs <= 0L) {
            return@withContext sourceFile
        }

        // Preserve original resolution up to 720p long edge, rounded to even pixels
        val longest = max(info.width, info.height)
        val scale = if (longest > MAX_OUTPUT_LONG_SIDE) MAX_OUTPUT_LONG_SIDE.toFloat() / longest.toFloat() else 1f
        val outW = ((info.width * scale).toInt() and 0xFFFE).coerceAtLeast(16)
        val outH = ((info.height * scale).toInt() and 0xFFFE).coerceAtLeast(16)

        val pixelsRatio = (outW.toFloat() * outH.toFloat()) / (1280f * 720f)
        val targetBitrate = (BASE_720P_BITRATE * pixelsRatio)
            .toInt()
            .coerceIn(MIN_VIDEO_BITRATE, MAX_VIDEO_BITRATE)

        // Skip re-encoding if the video is already tightly compressed and within resolution limit
        if (scale >= 0.99f && info.bitrateBps in 1L..(targetBitrate * 1.15f).toLong()) {
            return@withContext sourceFile
        }

        val tempOut = File(destFile.parentFile ?: sourceFile.parentFile, "${destFile.name}.cmp.mp4")
        runCatching { tempOut.delete() }
        val ok = try {
            transcodeVideo(
                sourceFile = sourceFile,
                tempOut = tempOut,
                outW = outW,
                outH = outH,
                targetBitrate = targetBitrate,
                rotationDeg = info.rotationDeg,
                durationUs = info.durationUs,
                onProgress = onProgress
            )
        } catch (e: Exception) {
            Log.w(COMPRESS_TAG, "Video compression fallback to original: ${e.message}")
            false
        }

        if (ok && tempOut.exists() && tempOut.length() > 0L && tempOut.length() < (origSize * 0.92f).toLong()) {
            if (!tempOut.renameTo(destFile)) {
                tempOut.copyTo(destFile, overwrite = true)
                tempOut.delete()
            }
            Log.i(
                COMPRESS_TAG,
                "Compressed video ${(origSize / 1024)}KB -> ${(destFile.length() / 1024)}KB (${outW}x$outH)"
            )
            destFile
        } else {
            runCatching { tempOut.delete() }
            sourceFile
        }
    }

    private data class BasicVideoInfo(
        val width: Int,
        val height: Int,
        val rotationDeg: Int,
        val durationUs: Long,
        val bitrateBps: Long
    )

    private fun readBasicInfo(file: File): BasicVideoInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            BasicVideoInfo(w, h, rot, durMs * 1000L, br)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun transcodeVideo(
        sourceFile: File,
        tempOut: File,
        outW: Int,
        outH: Int,
        targetBitrate: Int,
        rotationDeg: Int,
        durationUs: Long,
        onProgress: (Float) -> Unit
    ): Boolean {
        var videoExtractor: MediaExtractor? = null
        var audioExtractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: EncoderInputSurface? = null
        var outputSurface: DecoderOutputSurface? = null
        var muxerStarted = false

        try {
            videoExtractor = MediaExtractor().apply { setDataSource(sourceFile.absolutePath) }
            val videoTrackIdx = findTrackIndex(videoExtractor, "video/") ?: return false
            videoExtractor.selectTrack(videoTrackIdx)
            val inVideoFormat = videoExtractor.getTrackFormat(videoTrackIdx)
            val inMime = inVideoFormat.getString(MediaFormat.KEY_MIME) ?: return false
            // Force decoder to emit unrotated sensor-oriented frames matching (outW, outH),
            // then preserve the exact original orientation via muxer.setOrientationHint(rotationDeg).
            if (inVideoFormat.containsKey(MediaFormat.KEY_ROTATION)) {
                runCatching { inVideoFormat.setInteger(MediaFormat.KEY_ROTATION, 0) }
            }

            val outVideoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, targetBitrate)
                val fps = if (inVideoFormat.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    runCatching { inVideoFormat.getInteger(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(30)
                } else 30
                setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceIn(15, 30))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(outVideoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            inputSurface = EncoderInputSurface(encoder.createInputSurface())
            inputSurface.makeCurrent()
            encoder.start()

            outputSurface = DecoderOutputSurface()
            decoder = MediaCodec.createDecoderByType(inMime).apply {
                configure(inVideoFormat, outputSurface.surface, null, 0)
                start()
            }

            muxer = MediaMuxer(tempOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val normalizedRot = ((rotationDeg % 360) + 360) % 360
            if (normalizedRot == 90 || normalizedRot == 180 || normalizedRot == 270) {
                runCatching { muxer.setOrientationHint(normalizedRot) }
            }

            // Prepare optional audio passthrough
            audioExtractor = MediaExtractor().apply { setDataSource(sourceFile.absolutePath) }
            val audioTrackIdx = findTrackIndex(audioExtractor, "audio/")
            val inAudioFormat = audioTrackIdx?.let {
                audioExtractor.selectTrack(it)
                audioExtractor.getTrackFormat(it)
            }
            val muxAudioTrack = if (inAudioFormat != null && audioTrackIdx != null) {
                runCatching { muxer.addTrack(inAudioFormat) }.getOrNull()
            } else null

            var muxVideoTrack = -1
            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var decodeDone = false
            var encodeDone = false
            var lastProgressEmit = 0f

            while (!encodeDone) {
                // Feed decoder
                if (!inputDone) {
                    val inBufIdx = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inBufIdx >= 0) {
                        val buf = decoder.getInputBuffer(inBufIdx) ?: continue
                        val sampleSize = videoExtractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inBufIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inBufIdx, 0, sampleSize, videoExtractor.sampleTime, 0)
                            videoExtractor.advance()
                        }
                    }
                }

                // Drain encoder
                var drainingEncoder = true
                while (drainingEncoder) {
                    val encOutIdx = encoder.dequeueOutputBuffer(encInfo, if (decodeDone) TIMEOUT_US else 0L)
                    when {
                        encOutIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            drainingEncoder = false
                        }
                        encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) return false
                            muxVideoTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        encOutIdx >= 0 -> {
                            val outBuf = encoder.getOutputBuffer(encOutIdx)
                            if (outBuf != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer.writeSampleData(muxVideoTrack, outBuf, encInfo)
                                val frac = (encInfo.presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                                if (frac - lastProgressEmit >= 0.04f || frac >= 0.99f) {
                                    lastProgressEmit = frac
                                    onProgress(frac)
                                }
                            }
                            encoder.releaseOutputBuffer(encOutIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encodeDone = true
                                drainingEncoder = false
                            }
                        }
                    }
                }

                // Drain decoder -> render to encoder surface
                if (!decodeDone) {
                    val decOutIdx = decoder.dequeueOutputBuffer(decInfo, TIMEOUT_US)
                    if (decOutIdx >= 0) {
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        val doRender = decInfo.size > 0
                        decoder.releaseOutputBuffer(decOutIdx, doRender)
                        if (doRender) {
                            outputSurface.awaitNewImage()
                            outputSurface.drawImage()
                            inputSurface.setPresentationTime(decInfo.presentationTimeUs * 1000L)
                            inputSurface.swapBuffers()
                        }
                        if (isEos) {
                            encoder.signalEndOfInputStream()
                            decodeDone = true
                        }
                    }
                }
            }

            // Copy audio track directly (fast, zero quality loss)
            if (muxerStarted && muxAudioTrack != null && audioTrackIdx != null) {
                val maxAudioSize = if (inAudioFormat?.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) == true) {
                    runCatching { inAudioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(256 * 1024)
                } else 256 * 1024
                val audioBuf = ByteBuffer.allocate(maxAudioSize.coerceAtLeast(64 * 1024))
                val audioInfo = MediaCodec.BufferInfo()
                while (true) {
                    audioBuf.clear()
                    val size = audioExtractor.readSampleData(audioBuf, 0)
                    if (size < 0) break
                    audioInfo.offset = 0
                    audioInfo.size = size
                    audioInfo.presentationTimeUs = audioExtractor.sampleTime
                    audioInfo.flags = audioExtractor.sampleFlags
                    runCatching { muxer.writeSampleData(muxAudioTrack, audioBuf, audioInfo) }
                    audioExtractor.advance()
                }
            }

            return muxerStarted
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { outputSurface?.release() }
            runCatching { inputSurface?.release() }
            runCatching { videoExtractor?.release() }
            runCatching { audioExtractor?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }
}

private class EncoderInputSurface(private val surface: Surface) {
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) { "Unable to initialize EGL14" }

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        check(EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, configs.size, numConfigs, 0)) {
            "Unable to find EGL config"
        }
        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface, surfaceAttribs, 0)
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "EGL window surface was null" }
    }

    fun makeCurrent() {
        check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) { "eglMakeCurrent failed" }
    }

    fun swapBuffers() {
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    fun setPresentationTime(nsecs: Long) {
        android.opengl.EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, nsecs)
    }

    fun release() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglReleaseThread()
            EGL14.eglTerminate(eglDisplay)
        }
        surface.release()
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }
}

private class DecoderOutputSurface : SurfaceTexture.OnFrameAvailableListener {
    private val frameSyncObject = Object()
    private var frameAvailable = false
    private val renderer = OesTextureRenderer()
    private val surfaceTexture: SurfaceTexture
    val surface: Surface

    init {
        renderer.init()
        surfaceTexture = SurfaceTexture(renderer.textureId)
        surfaceTexture.setOnFrameAvailableListener(this)
        surface = Surface(surfaceTexture)
    }

    override fun onFrameAvailable(st: SurfaceTexture?) {
        synchronized(frameSyncObject) {
            frameAvailable = true
            frameSyncObject.notifyAll()
        }
    }

    fun awaitNewImage() {
        synchronized(frameSyncObject) {
            var waited = 0
            while (!frameAvailable && waited < 25) {
                runCatching { frameSyncObject.wait(100) }
                waited++
            }
            frameAvailable = false
        }
        surfaceTexture.updateTexImage()
    }

    fun drawImage() {
        renderer.drawFrame(surfaceTexture)
    }

    fun release() {
        runCatching { surface.release() }
        runCatching { surfaceTexture.release() }
        runCatching { renderer.release() }
    }
}

private class OesTextureRenderer {
    private val quadData = floatArrayOf(
        -1f, -1f, 0f, 0f, 0f,
        1f, -1f, 0f, 1f, 0f,
        -1f, 1f, 0f, 0f, 1f,
        1f, 1f, 0f, 1f, 1f
    )
    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(quadData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(quadData)
            position(0)
        }
    private val mvpMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val stMatrix = FloatArray(16)
    private var program = 0
    private var mvpHandle = 0
    private var stHandle = 0
    private var posHandle = 0
    private var texHandle = 0
    var textureId = 0
        private set

    fun init() {
        val vs = compileShader(
            GLES20.GL_VERTEX_SHADER,
            """
            uniform mat4 uMVPMatrix;
            uniform mat4 uSTMatrix;
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            varying vec2 vTextureCoord;
            void main() {
              gl_Position = uMVPMatrix * aPosition;
              vTextureCoord = (uSTMatrix * aTextureCoord).xy;
            }
            """.trimIndent()
        )
        val fs = compileShader(
            GLES20.GL_FRAGMENT_SHADER,
            """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTextureCoord;
            uniform samplerExternalOES sTexture;
            void main() {
              gl_FragColor = texture2D(sTexture, vTextureCoord);
            }
            """.trimIndent()
        )
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        posHandle = GLES20.glGetAttribLocation(program, "aPosition")
        texHandle = GLES20.glGetAttribLocation(program, "aTextureCoord")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        stHandle = GLES20.glGetUniformLocation(program, "uSTMatrix")

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    fun drawFrame(st: SurfaceTexture) {
        st.getTransformMatrix(stMatrix)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 20, vertexBuffer)
        GLES20.glEnableVertexAttribArray(posHandle)

        vertexBuffer.position(3)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 20, vertexBuffer)
        GLES20.glEnableVertexAttribArray(texHandle)

        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(stHandle, 1, false, stMatrix, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glFinish()
    }

    fun release() {
        if (program != 0) GLES20.glDeleteProgram(program)
        if (textureId != 0) GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }
}
