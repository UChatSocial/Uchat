package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

private val PivotBody = Offset(120f, 198f)
private val PivotCrown = Offset(120f, 98f)
private val PivotLArm = Offset(76f, 154f)
private val PivotRArm = Offset(164f, 154f)

/**
 * Exact cached SVG vector paths for all 20 Pineapple Anna emotions.
 */
private object PineEmotionPaths {
    // 1. Happy Wave
    val happyLArm = parsePinePath("M74 156 C55 165, 53 180, 64 186")
    val happyRArm = parsePinePath("M164 152 C185 142, 197 125, 193 106")
    val happyBrowL = parsePinePath("M90 126 Q101 119 112 126")
    val happyBrowR = parsePinePath("M128 126 Q139 119 150 126")
    val happyMouth = parsePinePath("M101 162 Q120 187 139 162 Z")
    val happyTeeth = parsePinePath("M105 163 Q120 166 135 163")
    val happyTongue = parsePinePath("M110 173 Q120 166 130 173 Q120 182 110 173 Z")

    // 2. ROFL
    val roflEyeL = parsePinePath("M89 144 Q101 131 113 144")
    val roflEyeR = parsePinePath("M127 144 Q139 131 151 144")
    val roflTearL = parsePinePath("M84 146 C73 146, 67 154, 71 160 C75 165, 84 160, 84 146 Z")
    val roflTearR = parsePinePath("M156 146 C167 146, 173 154, 169 160 C165 165, 156 160, 156 146 Z")
    val roflMouth = parsePinePath("M95 156 Q120 152 145 156 Q143 187 120 187 Q97 187 95 156 Z")
    val roflTeeth = parsePinePath("M100 158 Q120 162 140 158")
    val roflTongue = parsePinePath("M107 175 Q120 166 133 175 Q120 185 107 175 Z")
    val roflArmL = parsePinePath("M72 162 C63 177, 78 193, 98 190")
    val roflArmR = parsePinePath("M168 162 C177 177, 162 193, 142 190")

    // 3. In Love
    val loveBrowL = parsePinePath("M92 126 Q101 121 110 126")
    val loveBrowR = parsePinePath("M130 126 Q139 121 148 126")
    val loveMouth = parsePinePath("M108 167 Q120 177 132 167")
    val loveHeart1 = parsePinePath("M62 118 C62 118, 52 111, 52 105 C52 101, 56 99, 59 101 C61 102, 62 104, 62 104 C62 104, 63 102, 65 101 C68 99, 72 101, 72 105 C72 111, 62 118, 62 118 Z")
    val loveHeart2 = parsePinePath("M180 106 C180 106, 171 99, 171 94 C171 90, 175 88, 178 90 C179 91, 180 93, 180 93 C180 93, 181 91, 182 90 C185 88, 189 90, 189 94 C189 99, 180 106, 180 106 Z")
    val loveArmL = parsePinePath("M74 166 C76 186, 98 188, 112 182")
    val loveArmR = parsePinePath("M166 166 C164 186, 142 188, 128 182")

    // 4. Cool / Swag
    val coolLArm = parsePinePath("M74 156 C52 163, 52 182, 74 188")
    val coolRArm = parsePinePath("M164 158 C184 156, 195 145, 195 132")
    val coolThumb = parsePinePath("M-3 -6 C-5 -18, 4 -20, 5 -7 Z")
    val coolBrowR = parsePinePath("M132 123 Q142 116 152 122")
    val coolLensL = parsePinePath("M80 135 Q100 133 116 138 Q115 157 98 157 Q80 157 80 135 Z")
    val coolLensR = parsePinePath("M124 138 Q140 133 160 135 Q160 157 142 157 Q125 157 124 138 Z")
    val coolGlareL = parsePinePath("M88 137 L96 137 L87 154 L81 154 Z")
    val coolGlareR = parsePinePath("M132 137 L140 137 L131 154 L125 154 Z")
    val coolMouth = parsePinePath("M106 171 Q124 176 139 165")

    // 5. Angry / Furious
    val angryLArm = parsePinePath("M74 152 C54 146, 46 134, 48 118")
    val angryRArm = parsePinePath("M166 152 C186 146, 194 134, 192 118")

    // 6. Crying / Sad
    val sadBrowL = parsePinePath("M88 134 Q101 128 113 124")
    val sadBrowR = parsePinePath("M152 134 Q139 128 127 124")
    val sadTear1 = parsePinePath("M96 156 C96 156, 91 164, 91 168 C91 171, 93 173, 96 173 C99 173, 101 171, 101 168 C101 164, 96 156, 96 156 Z")
    val sadTear2 = parsePinePath("M144 156 C144 156, 139 164, 139 168 C139 171, 141 173, 144 173 C147 173, 149 171, 149 168 C149 164, 144 156, 144 156 Z")
    val sadMouth = parsePinePath("M104 178 Q120 165 136 178")
    val sadArmL = parsePinePath("M72 162 C62 158, 70 144, 86 152")
    val sadArmR = parsePinePath("M168 162 C178 158, 170 144, 154 152")

    // 7. Shocked
    val shockBrowL = parsePinePath("M88 122 Q101 113 113 122")
    val shockBrowR = parsePinePath("M127 122 Q139 113 152 122")
    val shockArmL = parsePinePath("M72 162 C58 158, 62 142, 78 152")
    val shockArmR = parsePinePath("M168 162 C182 158, 178 142, 162 152")

    // 8. Winking / Flirty
    val winkLArm = parsePinePath("M74 158 C56 168, 56 184, 72 186")
    val winkRArm = parsePinePath("M164 154 C184 146, 194 132, 192 116")
    val winkEyeR = parsePinePath("M128 145 Q139 135 151 145")
    val winkBrowL = parsePinePath("M90 126 Q101 119 112 126")
    val winkBrowR = parsePinePath("M129 128 Q140 123 150 129")
    val winkMouth = parsePinePath("M105 168 Q122 178 138 164")

    // 9. Thinking
    val thinkLArm = parsePinePath("M74 160 C56 170, 58 186, 74 188")
    val thinkBrowR = parsePinePath("M128 126 Q139 116 150 124")
    val thinkMouth = parsePinePath("M110 172 Q121 169 131 173")
    val thinkRArm = parsePinePath("M166 162 C164 182, 144 190, 126 184")

    // 10. Sleepy
    val sleepLArm = parsePinePath("M74 162 C58 172, 60 186, 74 190")
    val sleepEyeL = parsePinePath("M90 144 Q101 151 112 144")
    val sleepEyeR = parsePinePath("M128 144 Q139 151 150 144")
    val sleepBrowL = parsePinePath("M90 132 Q101 129 112 133")
    val sleepBrowR = parsePinePath("M128 133 Q139 129 150 132")
    val sleepRArm = parsePinePath("M166 164 C166 180, 146 184, 132 174")

    // 11. Party
    val partyHat = parsePinePath("M0 -24 L-16 14 L16 14 Z")
    val partyLArm = parsePinePath("M74 150 C52 136, 44 118, 48 98")
    val partyRArm = parsePinePath("M166 150 C188 136, 196 118, 192 98")
    val partyMouth = parsePinePath("M98 161 Q120 189 142 161 Z")
    val partyTeeth = parsePinePath("M103 163 Q120 166 137 163")
    val partyTongue = parsePinePath("M110 174 Q120 167 130 174 Q120 183 110 174 Z")

    // 12. Nervous
    val nervousBrowL = parsePinePath("M88 132 Q101 124 113 128")
    val nervousBrowR = parsePinePath("M152 132 Q139 124 127 128")
    val nervousMouth = parsePinePath("M101 174 Q108 168 114 174 Q120 180 126 174 Q132 168 139 174")
    val nervousSweat = parsePinePath("M158 114 C158 114, 152 124, 152 128 C152 131.5, 154.7 134, 158 134 C161.3 134, 164 131.5, 164 128 C164 124, 158 114, 158 114 Z")
    val nervousArmL = parsePinePath("M74 166 C76 184, 96 190, 110 186")
    val nervousArmR = parsePinePath("M166 166 C164 184, 144 190, 130 186")

    // 13. Silly
    val sillyLArm = parsePinePath("M74 160 C54 168, 54 184, 70 188")
    val sillyRArm = parsePinePath("M164 152 C186 140, 196 122, 190 104")
    val sillyBrowL = parsePinePath("M90 124 Q101 118 112 126")
    val sillyBrowR = parsePinePath("M128 128 Q139 118 150 124")
    val sillyMouth = parsePinePath("M102 164 Q120 176 138 164")
    val sillyTongue = parsePinePath("M114 169 C114 189, 132 189, 132 168 Z")

    // 14. Shy Blush
    val shyBrowL = parsePinePath("M90 128 Q101 124 111 128")
    val shyBrowR = parsePinePath("M129 128 Q139 124 149 128")
    val shyMouth = parsePinePath("M113 170 Q120 175 127 170")
    val shyArmL = parsePinePath("M74 166 C76 184, 94 188, 109 186")
    val shyArmR = parsePinePath("M166 166 C164 184, 146 188, 131 186")

    // 15. Dizzy
    val dizzyLArm = parsePinePath("M74 160 C56 170, 58 186, 74 188")
    val dizzyRArm = parsePinePath("M164 148 C184 134, 184 102, 152 88")
    val dizzySpiralL = parsePinePath("M101 144 m0,-1 a2,2 0 1,1 -2,2 a4.5,4.5 0 1,1 4.5,4.5 a7.5,7.5 0 1,1 -7.5,-7.5")
    val dizzySpiralR = parsePinePath("M139 144 m0,-1 a2,2 0 1,1 -2,2 a4.5,4.5 0 1,1 4.5,4.5 a7.5,7.5 0 1,1 -7.5,-7.5")
    val dizzyMouth = parsePinePath("M103 174 Q112 167 120 174 Q128 181 137 173")

    // 16. Proud / Flexing
    val proudLArm = parsePinePath("M74 156 C48 156, 44 134, 62 126")
    val proudRArm = parsePinePath("M166 156 C192 156, 196 134, 178 126")
    val proudBrowL = parsePinePath("M89 126 Q101 120 113 128")
    val proudBrowR = parsePinePath("M151 126 Q139 120 127 128")
    val proudMouth = parsePinePath("M102 166 Q120 182 138 166 Z")
    val proudGleamL = parsePinePath("M44 108 L47 116 L55 119 L47 122 L44 130 L41 122 L33 119 L41 116 Z")
    val proudGleamR = parsePinePath("M196 108 L199 116 L207 119 L199 122 L196 130 L193 122 L185 119 L193 116 Z")

    // 17. Disgusted / Ew
    val ewRArm = parsePinePath("M164 156 C184 154, 196 144, 198 130")
    val ewEyeL = parsePinePath("M89 138 L112 146 L89 152")
    val ewEyeR = parsePinePath("M151 138 L128 146 L151 152")
    val ewMouth = parsePinePath("M104 174 Q120 163 136 174")
    val ewTongue = parsePinePath("M113 171 C113 187, 127 187, 127 171 Z")

    // 18. Scared / Terrified
    val scaredBrowL = parsePinePath("M88 128 Q101 118 113 124")
    val scaredBrowR = parsePinePath("M152 128 Q139 118 127 124")
    val scaredArmL = parsePinePath("M74 162 C64 152, 68 136, 82 140")
    val scaredArmR = parsePinePath("M166 162 C176 152, 172 136, 158 140")

    // 19. Smug / Mischievous
    val smugLidL = parsePinePath("M89 139 L113 142 L113 132 L89 132 Z")
    val smugLidR = parsePinePath("M127 142 L151 139 L151 132 L127 132 Z")
    val smugMouth = parsePinePath("M104 171 Q124 177 140 164")
    val smugArmL = parsePinePath("M74 166 C78 186, 102 190, 116 184")
    val smugArmR = parsePinePath("M166 166 C162 186, 138 190, 124 184")

    // 20. Grateful / Namaste
    val namasteEyeL = parsePinePath("M90 145 Q101 136 112 145")
    val namasteEyeR = parsePinePath("M128 145 Q139 136 150 145")
    val namasteMouth = parsePinePath("M108 164 Q120 173 132 164")
    val namasteArmL = parsePinePath("M74 166 C78 186, 102 188, 116 180")
    val namasteArmR = parsePinePath("M166 166 C162 186, 138 188, 124 180")
    val namastePalmL = parsePinePath("M120 162 C113 168, 112 184, 118 190 L120 190 Z")
    val namastePalmR = parsePinePath("M120 162 C127 168, 128 184, 122 190 L120 190 Z")
}

private val HeavySansTypeface: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

private fun DrawScope.drawSvgText(
    text: String,
    x: Float,
    y: Float,
    fontSize: Float,
    fillColor: Color,
    strokeColor: Color? = null,
    strokeWidth: Float = 0f,
    alpha: Float = 1f
) {
    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = HeavySansTypeface
            textSize = fontSize
            isFakeBoldText = true
        }
        if (strokeColor != null && strokeWidth > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokeWidth
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = strokeColor.copy(alpha = strokeColor.alpha * alpha).toArgb()
            nc.drawText(text, x, y, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = fillColor.copy(alpha = fillColor.alpha * alpha).toArgb()
        nc.drawText(text, x, y, paint)
    }
}

private fun DrawScope.drawRoundStroke(path: Path, color: Color, width: Float, join: StrokeJoin = StrokeJoin.Miter) {
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = width, cap = StrokeCap.Round, join = join)
    )
}

internal fun DrawScope.drawPineappleEmotion(variant: PineappleStickerVariant, timeSec: Float) {
    when (variant) {
        PineappleStickerVariant.HAPPY_WAVE -> drawHappyWave(timeSec)
        PineappleStickerVariant.ROFL -> drawRofl(timeSec)
        PineappleStickerVariant.IN_LOVE -> drawInLove(timeSec)
        PineappleStickerVariant.COOL_SWAG -> drawCoolSwag(timeSec)
        PineappleStickerVariant.ANGRY_FURIOUS -> drawAngryFurious(timeSec)
        PineappleStickerVariant.CRYING_SAD -> drawCryingSad(timeSec)
        PineappleStickerVariant.SHOCKED -> drawShocked(timeSec)
        PineappleStickerVariant.WINKING_FLIRTY -> drawWinkingFlirty(timeSec)
        PineappleStickerVariant.THINKING -> drawThinking(timeSec)
        PineappleStickerVariant.SLEEPY -> drawSleepy(timeSec)
        PineappleStickerVariant.PARTY -> drawParty(timeSec)
        PineappleStickerVariant.NERVOUS -> drawNervous(timeSec)
        PineappleStickerVariant.SILLY -> drawSilly(timeSec)
        PineappleStickerVariant.SHY_BLUSH -> drawShyBlush(timeSec)
        PineappleStickerVariant.DIZZY -> drawDizzy(timeSec)
        PineappleStickerVariant.PROUD_FLEX -> drawProudFlex(timeSec)
        PineappleStickerVariant.DISGUSTED -> drawDisgusted(timeSec)
        PineappleStickerVariant.SCARED -> drawScared(timeSec)
        PineappleStickerVariant.SMUG -> drawSmug(timeSec)
        PineappleStickerVariant.GRATEFUL_NAMASTE -> drawGratefulNamaste(timeSec)
    }
}

// 1. Happy Wave
private fun DrawScope.drawHappyWave(t: Float) {
    val pBody = pinePhase(t, 1.45f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.45f to -9f, 0.75f to 1f, 1f to 0f))
    val sx = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.45f to 0.98f, 0.75f to 1.02f, 1f to 1f))
    val sy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.45f to 1.03f, 0.75f to 0.98f, 1f to 1f))
    val shadowScale = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.45f to 0.84f, 1f to 1f))
    val shadowAlpha = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0.70f, 0.45f to 0.42f, 1f to 0.70f))
    val crownRot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -2f, 0.5f to 2.5f, 1f to -2f))
    val pWave = pinePhase(t, 0.85f)
    val waveRot = evalKeyframes(pWave, ::pineEaseInOut, listOf(0f to 0f, 0.25f to -26f, 0.5f to 10f, 0.75f to -22f, 1f to 0f))

    drawFloorShadow(scale = shadowScale, alphaMul = shadowAlpha)
    withTransform({
        translate(0f, ty)
        scale(sx, sy, pivot = PivotBody)
    }) {
        drawArmPath(PineEmotionPaths.happyLArm)
        drawHandCircle(66f, 185f, 7.5f)
        withTransform({ rotate(waveRot, pivot = PivotRArm) }) {
            drawArmPath(PineEmotionPaths.happyRArm)
            drawOpenHand(193f, 102f, 14f)
        }
        withTransform({ rotate(crownRot, pivot = PivotCrown) }) { drawPineCrown() }
        drawPineBody()
        drawOval(PineColors.BlushPink.copy(alpha = 0.5f), Offset(81f, 155f), Size(18f, 10f))
        drawOval(PineColors.BlushPink.copy(alpha = 0.5f), Offset(141f, 155f), Size(18f, 10f))
        drawHumanEye(101f, 143f, 10f, 11.5f, 0f, 0f, 5.2f, true, t)
        drawHumanEye(139f, 143f, 10f, 11.5f, 0f, 0f, 5.2f, true, t)
        drawRoundStroke(PineEmotionPaths.happyBrowL, PineColors.BrowBrown, 3.2f)
        drawRoundStroke(PineEmotionPaths.happyBrowR, PineColors.BrowBrown, 3.2f)
        drawPath(PineEmotionPaths.happyMouth, PineColors.MouthInside)
        drawPath(PineEmotionPaths.happyMouth, PineColors.MouthDark, style = Stroke(2f, join = StrokeJoin.Round))
        drawRoundStroke(PineEmotionPaths.happyTeeth, Color.White, 3f)
        drawPath(PineEmotionPaths.happyTongue, PineColors.BlushPink)
    }
}

// 2. Laughing Out Loud (ROFL)
private fun DrawScope.drawRofl(t: Float) {
    val pBody = pinePhase(t, 0.55f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.2f to -7f, 0.4f to 2f, 0.6f to -6f, 0.8f to 1f, 1f to 0f))
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.2f to -4f, 0.4f to 4f, 0.6f to -3f, 0.8f to 3f, 1f to 0f))
    val pTearL = pinePhase(t, 1.05f, 0f)
    val pTearR = pinePhase(t, 1.05f, 0.28f)

    drawFloorShadow()
    withTransform({
        translate(0f, ty)
        rotate(rot, pivot = PivotBody)
    }) {
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.roflEyeL, PineColors.LineEyeDark, 4.2f)
        drawRoundStroke(PineEmotionPaths.roflEyeR, PineColors.LineEyeDark, 4.2f)

        // Left flying laugh tear
        val tlE = pineEaseOut(pTearL)
        val tlAlpha = evalKeyframes(pTearL, ::pineEaseOut, listOf(0f to 0f, 0.2f to 1f, 1f to 0f))
        if (tlAlpha > 0.01f) {
            withTransform({
                translate(-24f * tlE, 14f * tlE)
                scale(0.5f + 0.6f * tlE, 0.5f + 0.6f * tlE, pivot = Offset(77f, 155f))
            }) {
                drawPath(PineEmotionPaths.roflTearL, brush = localTearBrush(77f, 155f, 10f), alpha = tlAlpha)
                drawPath(PineEmotionPaths.roflTearL, color = PineColors.TearStroke.copy(alpha = tlAlpha), style = Stroke(1.2f))
            }
        }
        // Right flying laugh tear
        val trE = pineEaseOut(pTearR)
        val trAlpha = evalKeyframes(pTearR, ::pineEaseOut, listOf(0f to 0f, 0.2f to 1f, 1f to 0f))
        if (trAlpha > 0.01f) {
            withTransform({
                translate(24f * trE, 14f * trE)
                scale(0.5f + 0.6f * trE, 0.5f + 0.6f * trE, pivot = Offset(163f, 155f))
            }) {
                drawPath(PineEmotionPaths.roflTearR, brush = localTearBrush(163f, 155f, 10f), alpha = trAlpha)
                drawPath(PineEmotionPaths.roflTearR, color = PineColors.TearStroke.copy(alpha = trAlpha), style = Stroke(1.2f))
            }
        }

        drawPath(PineEmotionPaths.roflMouth, PineColors.MouthInside)
        drawPath(PineEmotionPaths.roflMouth, PineColors.MouthDark, style = Stroke(2.2f))
        drawRoundStroke(PineEmotionPaths.roflTeeth, Color.White, 3.6f)
        drawPath(PineEmotionPaths.roflTongue, PineColors.BlushPink)
        drawArmPath(PineEmotionPaths.roflArmL)
        drawHandCircle(99f, 190f, 8f)
        drawArmPath(PineEmotionPaths.roflArmR)
        drawHandCircle(141f, 190f, 8f)
    }
}

// 3. In Love
private fun DrawScope.drawInLove(t: Float) {
    val pBody = pinePhase(t, 2.3f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -3.5f, 0.5f to 3.5f, 1f to -3.5f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -5f, 1f to 0f))
    val pH1 = pinePhase(t, 2.1f, 0f)
    val pH2 = pinePhase(t, 2.1f, 0.85f)

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawPineCrown()
        drawPineBody()
        drawOval(PineColors.BlushRose.copy(alpha = 0.52f), Offset(79f, 155f), Size(20f, 12f))
        drawOval(PineColors.BlushRose.copy(alpha = 0.52f), Offset(141f, 155f), Size(20f, 12f))
        drawHumanEye(101f, 143f, 11.5f, 13f, 0f, -1f, 6.2f, true, t)
        drawHumanEye(139f, 143f, 11.5f, 13f, 0f, -1f, 6.2f, true, t)
        drawRoundStroke(PineEmotionPaths.loveBrowL, PineColors.BrowBrown, 2.8f)
        drawRoundStroke(PineEmotionPaths.loveBrowR, PineColors.BrowBrown, 2.8f)
        drawRoundStroke(PineEmotionPaths.loveMouth, PineColors.MouthDark, 3.2f)

        // Floating heart 1
        val h1E = pineEaseOut(pH1)
        val h1Alpha = evalKeyframes(pH1, ::pineEaseOut, listOf(0f to 0f, 0.25f to 1f, 0.8f to 0.9f, 1f to 0f))
        if (h1Alpha > 0.01f) {
            withTransform({
                translate(0f, 8f + (-38f) * h1E)
                scale(0.45f + 0.7f * h1E, 0.45f + 0.7f * h1E, pivot = Offset(62f, 108f))
            }) {
                drawPath(PineEmotionPaths.loveHeart1, color = PineColors.BlushRose.copy(alpha = h1Alpha))
                drawPath(PineEmotionPaths.loveHeart1, color = Color(0xFF9F1239).copy(alpha = h1Alpha), style = Stroke(1f))
            }
        }
        // Floating heart 2
        val h2E = pineEaseOut(pH2)
        val h2Alpha = evalKeyframes(pH2, ::pineEaseOut, listOf(0f to 0f, 0.25f to 1f, 0.8f to 0.9f, 1f to 0f))
        if (h2Alpha > 0.01f) {
            withTransform({
                translate(0f, 8f + (-38f) * h2E)
                scale(0.45f + 0.7f * h2E, 0.45f + 0.7f * h2E, pivot = Offset(180f, 97f))
            }) {
                drawPath(PineEmotionPaths.loveHeart2, color = PineColors.BlushPink.copy(alpha = h2Alpha))
                drawPath(PineEmotionPaths.loveHeart2, color = Color(0xFFBE123C).copy(alpha = h2Alpha), style = Stroke(1f))
            }
        }

        drawArmPath(PineEmotionPaths.loveArmL)
        drawArmPath(PineEmotionPaths.loveArmR)
        drawHandCircle(114f, 182f, 8f)
        drawHandCircle(126f, 182f, 8f)
    }
}

// 4. Cool / Swag
private fun DrawScope.drawCoolSwag(t: Float) {
    val pBody = pinePhase(t, 2.2f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -4f, 1f to 0f))
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -2f, 0.5f to 2.5f, 1f to -2f))
    val pShades = pinePhase(t, 3.6f)
    val shadesTy = evalKeyframes(pShades, ::pineEaseInOut, listOf(0f to 0f, 0.6f to 0f, 0.75f to 5f, 0.88f to 5f, 1f to 0f))
    val shadesRot = evalKeyframes(pShades, ::pineEaseInOut, listOf(0f to 0f, 0.6f to 0f, 0.75f to -2f, 0.88f to -2f, 1f to 0f))
    val pThumb = pinePhase(t, 1.5f)
    val thumbRot = evalKeyframes(pThumb, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -14f, 1f to 0f))
    val thumbTy = evalKeyframes(pThumb, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -3f, 1f to 0f))

    drawFloorShadow()
    withTransform({
        translate(0f, ty)
        rotate(rot, pivot = PivotBody)
    }) {
        drawArmPath(PineEmotionPaths.coolLArm)
        withTransform({
            rotate(thumbRot, pivot = PivotRArm)
            translate(0f, thumbTy)
        }) {
            drawArmPath(PineEmotionPaths.coolRArm)
            withTransform({ translate(195f, 128f) }) {
                val hBrush = localHandBrush(-8f, -18f, 17f, 28f)
                drawRoundRect(hBrush, Offset(-8f, -6f), Size(17f, 16f), CornerRadius(6f, 6f))
                drawRoundRect(PineColors.BodyOutline, Offset(-8f, -6f), Size(17f, 16f), CornerRadius(6f, 6f), style = Stroke(1.5f))
                drawPath(PineEmotionPaths.coolThumb, brush = hBrush)
                drawPath(PineEmotionPaths.coolThumb, color = PineColors.BodyOutline, style = Stroke(1.5f))
            }
        }
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.coolBrowR, PineColors.BrowBrown, 3.2f)

        withTransform({
            translate(0f, shadesTy)
            rotate(shadesRot, pivot = Offset(120f, 142f))
        }) {
            drawLine(PineColors.PupilDark, Offset(74f, 139f), Offset(166f, 139f), strokeWidth = 4.5f, cap = StrokeCap.Round)
            drawPath(PineEmotionPaths.coolLensL, brush = PineColors.ShadesGrad)
            drawPath(PineEmotionPaths.coolLensL, color = PineColors.PupilDark, style = Stroke(2.8f))
            drawPath(PineEmotionPaths.coolLensR, brush = PineColors.ShadesGrad)
            drawPath(PineEmotionPaths.coolLensR, color = PineColors.PupilDark, style = Stroke(2.8f))
            drawPath(PineEmotionPaths.coolGlareL, color = Color.White.copy(alpha = 0.35f))
            drawPath(PineEmotionPaths.coolGlareR, color = Color.White.copy(alpha = 0.35f))
        }
        drawRoundStroke(PineEmotionPaths.coolMouth, PineColors.MouthDark, 3.6f)
    }
}

// 5. Angry / Furious
private fun DrawScope.drawAngryFurious(t: Float) {
    val pBody = pinePhase(t, 0.6f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.25f to -4f, 0.5f to 2f, 0.75f to -3f, 1f to 0f))
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.25f to -2.5f, 0.5f to 0f, 0.75f to 2.5f, 1f to 0f))
    val sx = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.25f to 1f, 0.5f to 1.04f, 0.75f to 1f, 1f to 1f))
    val sy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.25f to 1f, 0.5f to 0.96f, 0.75f to 1f, 1f to 1f))
    val pLArm = pinePhase(t, 0.35f, 0f)
    val pRArm = pinePhase(t, 0.35f, 0.15f)
    val lTy = evalKeyframes(pLArm, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -6f, 1f to 0f))
    val lRot = evalKeyframes(pLArm, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -12f, 1f to 0f))
    val rTy = evalKeyframes(pRArm, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -6f, 1f to 0f))
    val rRot = evalKeyframes(pRArm, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -12f, 1f to 0f))
    val pS1 = pinePhase(t, 1.3f, 0f)
    val pS2 = pinePhase(t, 1.3f, 0.65f)

    drawFloorShadow()
    withTransform({
        translate(0f, ty)
        rotate(rot, pivot = PivotBody)
        scale(sx, sy, pivot = PivotBody)
    }) {
        withTransform({
            translate(0f, lTy)
            rotate(lRot, pivot = PivotLArm)
        }) {
            drawArmPath(PineEmotionPaths.angryLArm, PineColors.AngryOutline)
            drawFistHand(48f, 114f, -15f)
        }
        withTransform({
            translate(0f, rTy)
            rotate(rRot, pivot = PivotRArm)
        }) {
            drawArmPath(PineEmotionPaths.angryRArm, PineColors.AngryOutline)
            drawFistHand(192f, 114f, 15f)
        }
        drawPineCrown()
        drawPineBody(angry = true)
        drawHumanEye(101f, 146f, 9.5f, 10f, 1f, 0f, 4.5f, false, t)
        drawHumanEye(139f, 146f, 9.5f, 10f, -1f, 0f, 4.5f, false, t)
        drawLine(PineColors.MouthDark, Offset(85f, 131f), Offset(115f, 142f), strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(PineColors.MouthDark, Offset(155f, 131f), Offset(125f, 142f), strokeWidth = 5f, cap = StrokeCap.Round)

        drawRoundRect(Color.White, Offset(102f, 166f), Size(36f, 13f), CornerRadius(5f, 5f))
        drawRoundRect(PineColors.MouthDark, Offset(102f, 166f), Size(36f, 13f), CornerRadius(5f, 5f), style = Stroke(2.4f))
        drawLine(PineColors.MouthDark, Offset(102f, 172.5f), Offset(138f, 172.5f), strokeWidth = 1.8f)
        drawLine(PineColors.MouthDark, Offset(114f, 166f), Offset(114f, 179f), strokeWidth = 1.5f)
        drawLine(PineColors.MouthDark, Offset(126f, 166f), Offset(126f, 179f), strokeWidth = 1.5f)

        // Steam puffs
        val s1E = pineEaseOut(pS1)
        val s1A = evalKeyframes(pS1, ::pineEaseOut, listOf(0f to 0f, 0.35f to 0.9f, 1f to 0f))
        if (s1A > 0.01f) {
            withTransform({
                translate(0f, 6f - 30f * s1E)
                scale(0.5f + 0.8f * s1E, 0.5f + 0.8f * s1E, pivot = Offset(66f, 108f))
            }) {
                drawCircle(Color(0xFFF1F5F9).copy(alpha = s1A), 8f, Offset(62f, 110f))
                drawCircle(Color(0xFF94A3B8).copy(alpha = s1A), 8f, Offset(62f, 110f), style = Stroke(1.2f))
                drawCircle(Color(0xFFF1F5F9).copy(alpha = s1A), 6f, Offset(71f, 106f))
                drawCircle(Color(0xFF94A3B8).copy(alpha = s1A), 6f, Offset(71f, 106f), style = Stroke(1.2f))
            }
        }
        val s2E = pineEaseOut(pS2)
        val s2A = evalKeyframes(pS2, ::pineEaseOut, listOf(0f to 0f, 0.35f to 0.9f, 1f to 0f))
        if (s2A > 0.01f) {
            withTransform({
                translate(0f, 6f - 30f * s2E)
                scale(0.5f + 0.8f * s2E, 0.5f + 0.8f * s2E, pivot = Offset(180f, 92f))
            }) {
                drawCircle(Color(0xFFF1F5F9).copy(alpha = s2A), 7.5f, Offset(176f, 94f))
                drawCircle(Color(0xFF94A3B8).copy(alpha = s2A), 7.5f, Offset(176f, 94f), style = Stroke(1.2f))
                drawCircle(Color(0xFFF1F5F9).copy(alpha = s2A), 5.5f, Offset(184f, 90f))
                drawCircle(Color(0xFF94A3B8).copy(alpha = s2A), 5.5f, Offset(184f, 90f), style = Stroke(1.2f))
            }
        }
    }
}

// 6. Crying / Sad
private fun DrawScope.drawCryingSad(t: Float) {
    val pBody = pinePhase(t, 1.8f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 3f, 1f to 0f))
    val sy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.5f to 0.97f, 1f to 1f))
    val crownSy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0.92f, 0.5f to 0.88f, 1f to 0.92f))
    val crownTy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 4f, 0.5f to 6f, 1f to 4f))
    val pT1 = pinePhase(t, 1.2f, 0f)
    val pT2 = pinePhase(t, 1.2f, 0.6f)

    drawFloorShadow()
    withTransform({
        translate(0f, ty)
        scale(1f, sy, pivot = PivotBody)
    }) {
        withTransform({
            scale(1f, crownSy, pivot = PivotCrown)
            translate(0f, crownTy)
        }) { drawPineCrown() }
        drawPineBody()
        drawHumanEye(101f, 146f, 10f, 11.5f, 0f, 2f, 5.2f, false, t)
        drawHumanEye(139f, 146f, 10f, 11.5f, 0f, 2f, 5.2f, false, t)
        drawRoundStroke(PineEmotionPaths.sadBrowL, PineColors.BrowBrown, 3.4f)
        drawRoundStroke(PineEmotionPaths.sadBrowR, PineColors.BrowBrown, 3.4f)

        val t1A = evalKeyframes(pT1, ::pineEaseLinear, listOf(0f to 0f, 0.2f to 1f, 0.85f to 0.95f, 1f to 0f))
        if (t1A > 0.01f) {
            withTransform({ translate(0f, 24f * pT1) }) {
                drawPath(PineEmotionPaths.sadTear1, brush = localTearBrush(96f, 166f, 9f), alpha = t1A)
            }
        }
        val t2A = evalKeyframes(pT2, ::pineEaseLinear, listOf(0f to 0f, 0.2f to 1f, 0.85f to 0.95f, 1f to 0f))
        if (t2A > 0.01f) {
            withTransform({ translate(0f, 24f * pT2) }) {
                drawPath(PineEmotionPaths.sadTear2, brush = localTearBrush(144f, 166f, 9f), alpha = t2A)
            }
        }

        drawRoundStroke(PineEmotionPaths.sadMouth, PineColors.MouthDark, 3.6f)
        drawArmPath(PineEmotionPaths.sadArmL)
        drawHandCircle(88f, 153f, 7.5f)
        drawArmPath(PineEmotionPaths.sadArmR)
        drawHandCircle(152f, 153f, 7.5f)
    }
}

// 7. Shocked / Mind Blown
private fun DrawScope.drawShocked(t: Float) {
    val pBody = pinePhase(t, 0.18f)
    val tx = evalKeyframes(pBody, ::pineEaseLinear, listOf(0f to 0f, 0.25f to -2.2f, 0.5f to 2.2f, 0.75f to -1.5f, 1f to 0f))
    val ty = evalKeyframes(pBody, ::pineEaseLinear, listOf(0f to 0f, 0.25f to 1f, 0.5f to -1.5f, 0.75f to -1f, 1f to 0f))
    val pCrown = pinePhase(t, 0.6f)
    val cSx = evalKeyframes(pCrown, ::pineEaseInOut, listOf(0f to 1.06f, 0.5f to 1.12f, 1f to 1.06f))
    val cSy = evalKeyframes(pCrown, ::pineEaseInOut, listOf(0f to 1.08f, 0.5f to 1.14f, 1f to 1.08f))

    drawFloorShadow()
    withTransform({ translate(tx, ty) }) {
        withTransform({ scale(cSx, cSy, pivot = PivotCrown) }) { drawPineCrown() }
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.shockBrowL, PineColors.BrowBrown, 3.2f)
        drawRoundStroke(PineEmotionPaths.shockBrowR, PineColors.BrowBrown, 3.2f)
        drawHumanEye(101f, 143f, 11.5f, 13.5f, 0f, 0f, 2.8f, false, t)
        drawHumanEye(139f, 143f, 11.5f, 13.5f, 0f, 0f, 2.8f, false, t)
        drawOval(PineColors.MouthInside, Offset(110f, 161f), Size(20f, 28f))
        drawOval(PineColors.MouthDark, Offset(110f, 161f), Size(20f, 28f), style = Stroke(2.4f))
        drawOval(PineColors.BlushPink, Offset(114.5f, 179f), Size(11f, 8f))
        drawArmPath(PineEmotionPaths.shockArmL)
        drawHandEllipse(81f, 158f, 7.5f, 11f, rotDeg = -14f)
        drawArmPath(PineEmotionPaths.shockArmR)
        drawHandEllipse(159f, 158f, 7.5f, 11f, rotDeg = 14f)
    }
}

// 8. Winking / Flirty
private fun DrawScope.drawWinkingFlirty(t: Float) {
    val pBody = pinePhase(t, 2.2f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -4f, 0.5f to 3f, 1f to -4f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -5f, 1f to 0f))
    val pPeace = pinePhase(t, 1.4f)
    val peaceRot = evalKeyframes(pPeace, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -14f, 1f to 0f))

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawArmPath(PineEmotionPaths.winkLArm)
        withTransform({ rotate(peaceRot, pivot = PivotRArm) }) {
            drawArmPath(PineEmotionPaths.winkRArm)
            withTransform({ translate(192f, 112f) }) {
                val hBrush = localHandBrush(-9f, -17f, 18f, 27f)
                drawOval(hBrush, Offset(-8.5f, -6.5f), Size(17f, 17f))
                drawOval(PineColors.BodyOutline, Offset(-8.5f, -6.5f), Size(17f, 17f), style = Stroke(1.5f))
                drawLine(PineColors.BodyOutline, Offset(-4f, -4f), Offset(-9f, -17f), strokeWidth = 6.5f, cap = StrokeCap.Round)
                drawLine(hBrush, Offset(-4f, -4f), Offset(-9f, -17f), strokeWidth = 3.8f, cap = StrokeCap.Round)
                drawLine(PineColors.BodyOutline, Offset(3f, -4f), Offset(9f, -17f), strokeWidth = 6.5f, cap = StrokeCap.Round)
                drawLine(hBrush, Offset(3f, -4f), Offset(9f, -17f), strokeWidth = 3.8f, cap = StrokeCap.Round)
            }
        }
        drawPineCrown()
        drawPineBody()
        drawOval(PineColors.BlushPink.copy(alpha = 0.48f), Offset(81.5f, 155f), Size(17f, 10f))
        drawOval(PineColors.BlushPink.copy(alpha = 0.48f), Offset(141.5f, 155f), Size(17f, 10f))
        drawHumanEye(101f, 144f, 10.5f, 12f, 1.5f, 0f, 5.4f, true, t)
        drawRoundStroke(PineEmotionPaths.winkEyeR, PineColors.LineEyeDark, 4f)
        drawRoundStroke(PineEmotionPaths.winkBrowL, PineColors.BrowBrown, 3f)
        drawRoundStroke(PineEmotionPaths.winkBrowR, PineColors.BrowBrown, 3f)
        drawRoundStroke(PineEmotionPaths.winkMouth, PineColors.MouthDark, 3.6f)
    }
}

// 9. Thinking / Curious
private fun DrawScope.drawThinking(t: Float) {
    val pBody = pinePhase(t, 2.8f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -3f, 0.5f to 2f, 1f to -3f))
    val pQ = pinePhase(t, 1.8f)
    val qTy = evalKeyframes(pQ, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -7f, 1f to 0f))
    val qScale = evalKeyframes(pQ, ::pineEaseInOut, listOf(0f to 0.9f, 0.5f to 1.15f, 1f to 0.9f))
    val qAlpha = evalKeyframes(pQ, ::pineEaseInOut, listOf(0f to 0.65f, 0.5f to 1f, 1f to 0.65f))

    drawFloorShadow()
    withTransform({ rotate(rot, pivot = PivotBody) }) {
        drawArmPath(PineEmotionPaths.thinkLArm)
        drawPineCrown()
        drawPineBody()
        drawHumanEye(101f, 144f, 10f, 11.5f, 2.5f, -3f, 4.8f, true, t)
        drawHumanEye(139f, 144f, 10f, 11.5f, 2.5f, -3f, 4.8f, true, t)
        drawLine(PineColors.BrowBrown, Offset(90f, 129f), Offset(112f, 129f), strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawRoundStroke(PineEmotionPaths.thinkBrowR, PineColors.BrowBrown, 3.4f)
        drawRoundStroke(PineEmotionPaths.thinkMouth, PineColors.MouthDark, 3.4f)

        withTransform({
            translate(0f, qTy)
            scale(qScale, qScale, pivot = Offset(184f, 92f))
        }) {
            drawSvgText(
                text = "?",
                x = 180f,
                y = 96f,
                fontSize = 28f,
                fillColor = Color(0xFFF59E0B),
                strokeColor = PineColors.BodyOutline,
                strokeWidth = 1.6f,
                alpha = qAlpha
            )
        }

        drawArmPath(PineEmotionPaths.thinkRArm)
        drawHandEllipse(123f, 183f, 9f, 7f)
    }
}

// 10. Sleepy / Yawning
private fun DrawScope.drawSleepy(t: Float) {
    val pBody = pinePhase(t, 3.2f)
    val sx = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.5f to 1.025f, 1f to 1f))
    val sy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.5f to 0.975f, 1f to 1f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 2f, 1f to 0f))
    val pZ1 = pinePhase(t, 2.6f, 0f)
    val pZ2 = pinePhase(t, 2.6f, 1.3f)

    drawFloorShadow()
    withTransform({
        scale(sx, sy, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawArmPath(PineEmotionPaths.sleepLArm)
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.sleepEyeL, PineColors.LineEyeDark, 3.6f)
        drawRoundStroke(PineEmotionPaths.sleepEyeR, PineColors.LineEyeDark, 3.6f)
        drawRoundStroke(PineEmotionPaths.sleepBrowL, PineColors.BrowBrown, 2.6f)
        drawRoundStroke(PineEmotionPaths.sleepBrowR, PineColors.BrowBrown, 2.6f)
        drawOval(PineColors.MouthInside, Offset(109f, 159f), Size(22f, 26f))
        drawOval(PineColors.MouthDark, Offset(109f, 159f), Size(22f, 26f), style = Stroke(2.2f))
        drawOval(PineColors.BlushPink, Offset(114f, 176f), Size(12f, 8f))

        val z1E = pineEaseOut(pZ1)
        val z1A = evalKeyframes(pZ1, ::pineEaseOut, listOf(0f to 0f, 0.3f to 0.95f, 1f to 0f))
        if (z1A > 0.01f) {
            withTransform({
                translate(14f * z1E, 6f - 32f * z1E)
                scale(0.6f + 0.55f * z1E, 0.6f + 0.55f * z1E, pivot = Offset(170f, 102f))
            }) {
                drawSvgText("Z", 164f, 108f, 18f, Color(0xFF64748B), alpha = z1A)
            }
        }
        val z2E = pineEaseOut(pZ2)
        val z2A = evalKeyframes(pZ2, ::pineEaseOut, listOf(0f to 0f, 0.3f to 0.95f, 1f to 0f))
        if (z2A > 0.01f) {
            withTransform({
                translate(14f * z2E, 6f - 32f * z2E)
                scale(0.6f + 0.55f * z2E, 0.6f + 0.55f * z2E, pivot = Offset(182f, 85f))
            }) {
                drawSvgText("Z", 176f, 92f, 22f, Color(0xFF94A3B8), alpha = z2A)
            }
        }

        drawArmPath(PineEmotionPaths.sleepRArm)
        drawHandEllipse(130f, 173f, 9f, 8f)
    }
}

// 11. Party / Celebrating
private fun DrawScope.drawParty(t: Float) {
    val pBody = pinePhase(t, 0.9f)
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -11f, 1f to 0f))
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -2f, 0.5f to 2f, 1f to -2f))
    val shadowScale = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.45f to 0.84f, 1f to 1f))
    val shadowAlpha = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0.70f, 0.45f to 0.42f, 1f to 0.70f))
    val pArms = pinePhase(t, 0.45f)
    val lArmRot = evalKeyframes(pArms, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 16f, 1f to 0f))
    val rArmRot = evalKeyframes(pArms, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -16f, 1f to 0f))
    val pC1 = pinePhase(t, 1.5f, 0f)
    val pC2 = pinePhase(t, 1.5f, 0.5f)
    val pC3 = pinePhase(t, 1.5f, 1.0f)

    drawFloorShadow(scale = shadowScale, alphaMul = shadowAlpha)
    withTransform({
        translate(0f, ty)
        rotate(rot, pivot = PivotBody)
    }) {
        withTransform({ rotate(lArmRot, pivot = PivotLArm) }) {
            drawArmPath(PineEmotionPaths.partyLArm)
            drawOpenHand(48f, 94f, -18f)
        }
        withTransform({ rotate(rArmRot, pivot = PivotRArm) }) {
            drawArmPath(PineEmotionPaths.partyRArm)
            drawOpenHand(192f, 94f, 18f)
        }
        drawPineCrown()
        // Party Hat
        withTransform({
            translate(120f, 44f)
            rotate(10f, pivot = Offset.Zero)
        }) {
            drawPath(PineEmotionPaths.partyHat, Color(0xFFEC4899))
            drawPath(PineEmotionPaths.partyHat, Color(0xFF9D174D), style = Stroke(1.6f))
            drawLine(Color(0xFFFDE047), Offset(-10f, 2f), Offset(10f, 2f), strokeWidth = 3.5f)
            drawLine(Color(0xFF38BDF8), Offset(-6f, -8f), Offset(6f, -8f), strokeWidth = 3f)
            drawCircle(Color(0xFFFDE047), 5.5f, Offset(0f, -25f))
            drawCircle(Color(0xFFCA8A04), 5.5f, Offset(0f, -25f), style = Stroke(1.2f))
        }
        drawPineBody()
        drawOval(PineColors.BlushPink.copy(alpha = 0.52f), Offset(81.5f, 155f), Size(17f, 10f))
        drawOval(PineColors.BlushPink.copy(alpha = 0.52f), Offset(141.5f, 155f), Size(17f, 10f))
        drawHumanEye(101f, 143f, 10.5f, 12f, 0f, -1f, 5.4f, true, t)
        drawHumanEye(139f, 143f, 10.5f, 12f, 0f, -1f, 5.4f, true, t)
        drawPath(PineEmotionPaths.partyMouth, PineColors.MouthInside)
        drawPath(PineEmotionPaths.partyMouth, PineColors.MouthDark, style = Stroke(2f))
        drawRoundStroke(PineEmotionPaths.partyTeeth, Color.White, 3.2f)
        drawPath(PineEmotionPaths.partyTongue, PineColors.BlushPink)

        // Confetti 1
        val c1E = pineEaseOut(pC1)
        val c1A = evalKeyframes(pC1, ::pineEaseOut, listOf(0f to 0f, 0.25f to 1f, 1f to 0f))
        if (c1A > 0.01f) {
            withTransform({
                translate(0f, 6f - 28f * c1E)
                rotate(140f * c1E, pivot = Offset(59.5f, 75.5f))
                scale(0.5f + 0.6f * c1E, 0.5f + 0.6f * c1E, pivot = Offset(59.5f, 75.5f))
            }) {
                drawRoundRect(Color(0xFFEC4899).copy(alpha = c1A), Offset(56f, 72f), Size(7f, 7f), CornerRadius(1.5f, 1.5f))
            }
        }
        // Confetti 2
        val c2E = pineEaseOut(pC2)
        val c2A = evalKeyframes(pC2, ::pineEaseOut, listOf(0f to 0f, 0.25f to 1f, 1f to 0f))
        if (c2A > 0.01f) {
            withTransform({
                translate(0f, 6f - 28f * c2E)
                scale(0.5f + 0.6f * c2E, 0.5f + 0.6f * c2E, pivot = Offset(184f, 70f))
            }) {
                drawCircle(Color(0xFF38BDF8).copy(alpha = c2A), 4f, Offset(184f, 70f))
            }
        }
        // Confetti 3
        val c3E = pineEaseOut(pC3)
        val c3A = evalKeyframes(pC3, ::pineEaseOut, listOf(0f to 0f, 0.25f to 1f, 1f to 0f))
        if (c3A > 0.01f) {
            withTransform({
                translate(0f, 6f - 28f * c3E)
                rotate(140f * c3E, pivot = Offset(175f, 57f))
                scale(0.5f + 0.6f * c3E, 0.5f + 0.6f * c3E, pivot = Offset(175f, 57f))
            }) {
                drawRoundRect(Color(0xFFFACC15).copy(alpha = c3A), Offset(172f, 54f), Size(6f, 6f), CornerRadius(1f, 1f))
            }
        }
    }
}

// 12. Nervous / Sweating
private fun DrawScope.drawNervous(t: Float) {
    val pBody = pinePhase(t, 0.22f)
    val tx = evalKeyframes(pBody, ::pineEaseLinear, listOf(0f to 0f, 0.25f to -1.8f, 0.75f to 1.8f, 1f to 0f))
    val pDart = pinePhase(t, 2.6f)
    val dartX = evalKeyframes(pDart, ::pineEaseInOut, listOf(0f to 0f, 0.4f to 0f, 0.55f to 3f, 0.7f to 3f, 0.8f to -3f, 0.9f to -3f, 1f to 0f))
    val pSweat = pinePhase(t, 1.6f)
    val sweatTy = -4f + 22f * pineEaseIn(pSweat)
    val sweatA = evalKeyframes(pSweat, ::pineEaseIn, listOf(0f to 0f, 0.25f to 1f, 0.85f to 1f, 1f to 0f))

    drawFloorShadow()
    withTransform({ translate(tx, 0f) }) {
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.nervousBrowL, PineColors.BrowBrown, 3.2f)
        drawRoundStroke(PineEmotionPaths.nervousBrowR, PineColors.BrowBrown, 3.2f)

        // Sclera eyes + darting pupils
        for (cx in listOf(101f, 139f)) {
            val sBrush = Brush.radialGradient(
                0.00f to Color.White,
                0.72f to Color(0xFFF1F5F9),
                1.00f to Color(0xFFCBD5E1),
                center = Offset(cx - 10.5f + 21f * 0.42f, 144f - 12f + 24f * 0.38f),
                radius = 14.4f
            )
            drawOval(sBrush, Offset(cx - 10.5f, 132f), Size(21f, 24f))
            drawOval(PineColors.EyeStroke, Offset(cx - 10.5f, 132f), Size(21f, 24f), style = Stroke(1.6f))
        }
        withTransform({ translate(dartX, 0f) }) {
            for (cx in listOf(101f, 139f)) {
                val iBrush = Brush.radialGradient(
                    0.00f to Color(0xFF92400E),
                    0.55f to Color(0xFF451A03),
                    1.00f to Color(0xFF1E1B18),
                    center = Offset(cx - 0.7f, 143f),
                    radius = 5.2f
                )
                drawCircle(iBrush, 4.5f, Offset(cx, 144f))
                drawCircle(PineColors.PupilDark, 2.4f, Offset(cx, 144f))
                drawCircle(Color.White, 1.5f, Offset(cx - 1.5f, 142.5f))
            }
        }

        drawRoundStroke(PineEmotionPaths.nervousMouth, PineColors.MouthDark, 3.2f)
        if (sweatA > 0.01f) {
            withTransform({ translate(0f, sweatTy) }) {
                drawPath(PineEmotionPaths.nervousSweat, brush = localTearBrush(158f, 126f, 10f), alpha = sweatA)
                drawPath(PineEmotionPaths.nervousSweat, color = PineColors.TearStroke.copy(alpha = sweatA), style = Stroke(1.2f))
            }
        }
        drawArmPath(PineEmotionPaths.nervousArmL)
        drawArmPath(PineEmotionPaths.nervousArmR)
        drawHandCircle(112f, 186f, 7.5f)
        drawHandCircle(128f, 186f, 7.5f)
    }
}

// 13. Silly / Goofy
private fun DrawScope.drawSilly(t: Float) {
    val pBody = pinePhase(t, 1.3f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -5f, 0.5f to 5f, 1f to -5f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -6f, 1f to 0f))
    val pWave = pinePhase(t, 0.9f)
    val waveRot = evalKeyframes(pWave, ::pineEaseInOut, listOf(0f to 0f, 0.25f to -26f, 0.5f to 10f, 0.75f to -22f, 1f to 0f))

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawArmPath(PineEmotionPaths.sillyLArm)
        withTransform({ rotate(waveRot, pivot = PivotRArm) }) {
            drawArmPath(PineEmotionPaths.sillyRArm)
            drawOpenHand(190f, 100f, 16f)
        }
        drawPineCrown()
        drawPineBody()
        drawHumanEye(101f, 144f, 11f, 12.5f, 4f, 1f, 5f, false, t)
        drawHumanEye(139f, 144f, 11f, 12.5f, -4f, -1f, 5f, false, t)
        drawRoundStroke(PineEmotionPaths.sillyBrowL, PineColors.BrowBrown, 3f)
        drawRoundStroke(PineEmotionPaths.sillyBrowR, PineColors.BrowBrown, 3f)
        drawRoundStroke(PineEmotionPaths.sillyMouth, PineColors.MouthDark, 3.6f)
        drawPath(PineEmotionPaths.sillyTongue, PineColors.BlushPink)
        drawPath(PineEmotionPaths.sillyTongue, Color(0xFF9F1239), style = Stroke(1.8f))
        drawLine(Color(0xFF9F1239), Offset(123f, 170f), Offset(123f, 181f), strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
}

// 14. Blushing / Shy
private fun DrawScope.drawShyBlush(t: Float) {
    val pBody = pinePhase(t, 2.4f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -2f, 0.5f to 2f, 1f to -2f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -2f, 1f to 0f))
    val pPoke = pinePhase(t, 1.1f)
    val pokeX = evalKeyframes(pPoke, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 4f, 1f to 0f))

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawPineCrown()
        drawPineBody()
        drawOval(PineColors.BlushRose.copy(alpha = 0.58f), Offset(78f, 153.5f), Size(22f, 13f))
        drawOval(PineColors.BlushRose.copy(alpha = 0.58f), Offset(140f, 153.5f), Size(22f, 13f))
        drawHumanEye(101f, 144f, 10f, 11.5f, 3.5f, 1.5f, 5.2f, true, t)
        drawHumanEye(139f, 144f, 10f, 11.5f, 3.5f, 1.5f, 5.2f, true, t)
        drawRoundStroke(PineEmotionPaths.shyBrowL, PineColors.BrowBrown, 2.6f)
        drawRoundStroke(PineEmotionPaths.shyBrowR, PineColors.BrowBrown, 2.6f)
        drawRoundStroke(PineEmotionPaths.shyMouth, PineColors.MouthDark, 2.8f)

        withTransform({ translate(pokeX, 0f) }) {
            drawArmPath(PineEmotionPaths.shyArmL)
            drawHandCircle(112f, 186f, 6.5f, 1.4f)
        }
        withTransform({ translate(-pokeX, 0f) }) {
            drawArmPath(PineEmotionPaths.shyArmR)
            drawHandCircle(128f, 186f, 6.5f, 1.4f)
        }
    }
}

// 15. Confused / Dizzy
private fun DrawScope.drawDizzy(t: Float) {
    val pBody = pinePhase(t, 2.0f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -6f, 0.5f to 6f, 1f to -6f))
    val spiralAngle = pinePhase(t, 2.2f) * 360f

    drawFloorShadow()
    withTransform({ rotate(rot, pivot = PivotBody) }) {
        drawArmPath(PineEmotionPaths.dizzyLArm)
        drawArmPath(PineEmotionPaths.dizzyRArm)
        drawOpenHand(148f, 86f, -40f)
        drawPineCrown()
        drawPineBody()

        for ((cx, spiral) in listOf(101f to PineEmotionPaths.dizzySpiralL, 139f to PineEmotionPaths.dizzySpiralR)) {
            withTransform({ rotate(spiralAngle, pivot = Offset(cx, 144f)) }) {
                val sBrush = Brush.radialGradient(
                    0.00f to Color.White,
                    0.72f to Color(0xFFF1F5F9),
                    1.00f to Color(0xFFCBD5E1),
                    center = Offset(cx - 1.8f, 144f - 2.6f),
                    radius = 13.2f
                )
                drawCircle(sBrush, 11f, Offset(cx, 144f))
                drawCircle(PineColors.EyeStroke, 11f, Offset(cx, 144f), style = Stroke(1.6f))
                drawRoundStroke(spiral, PineColors.LineEyeDark, 2f)
            }
        }
        drawRoundStroke(PineEmotionPaths.dizzyMouth, PineColors.MouthDark, 3.4f)
    }
}

// 16. Proud / Flexing
private fun DrawScope.drawProudFlex(t: Float) {
    val pBody = pinePhase(t, 1.7f)
    val sx = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.5f to 1.04f, 1f to 1f))
    val sy = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 1f, 0.5f to 1.03f, 1f to 1f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -5f, 1f to 0f))
    val pG1 = pinePhase(t, 1.4f, 0f)
    val pG2 = pinePhase(t, 1.4f, 0.6f)

    drawFloorShadow()
    withTransform({
        scale(sx, sy, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawArmPath(PineEmotionPaths.proudLArm)
        drawFistHand(64f, 125f, -20f)
        drawArmPath(PineEmotionPaths.proudRArm)
        drawFistHand(176f, 125f, 20f)
        drawPineCrown()
        drawPineBody()
        drawHumanEye(101f, 144f, 10f, 11f, 0f, -1f, 5.2f, true, t)
        drawHumanEye(139f, 144f, 10f, 11f, 0f, -1f, 5.2f, true, t)
        drawRoundStroke(PineEmotionPaths.proudBrowL, PineColors.BrowBrown, 3.4f)
        drawRoundStroke(PineEmotionPaths.proudBrowR, PineColors.BrowBrown, 3.4f)
        drawPath(PineEmotionPaths.proudMouth, Color.White)
        drawPath(PineEmotionPaths.proudMouth, PineColors.MouthDark, style = Stroke(2.2f, join = StrokeJoin.Round))

        drawGleam(PineEmotionPaths.proudGleamL, Offset(44f, 119f), pG1)
        drawGleam(PineEmotionPaths.proudGleamR, Offset(196f, 119f), pG2)
    }
}

private fun DrawScope.drawGleam(path: Path, pivot: Offset, phase: Float) {
    val gAlpha = evalKeyframes(phase, ::pineEaseInOut, listOf(0f to 0.2f, 0.5f to 1f, 1f to 0.2f))
    val gScale = evalKeyframes(phase, ::pineEaseInOut, listOf(0f to 0.6f, 0.5f to 1.25f, 1f to 0.6f))
    val gRot = evalKeyframes(phase, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 25f, 1f to 0f))
    withTransform({
        scale(gScale, gScale, pivot = pivot)
        rotate(gRot, pivot = pivot)
    }) {
        drawPath(path, color = Color(0xFFFDE047).copy(alpha = gAlpha))
        drawPath(path, color = Color(0xFFCA8A04).copy(alpha = gAlpha), style = Stroke(1f))
    }
}

// 17. Disgusted / Ew
private fun DrawScope.drawDisgusted(t: Float) {
    val pBody = pinePhase(t, 1.8f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -4f, 0.5f to -7f, 1f to -4f))
    val tx = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to -2f, 0.5f to -5f, 1f to -2f))

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(tx, 0f)
    }) {
        drawArmPath(PineEmotionPaths.ewRArm)
        drawOpenHand(199f, 126f, 22f)
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.ewEyeL, PineColors.LineEyeDark, 3.8f, StrokeJoin.Round)
        drawRoundStroke(PineEmotionPaths.ewEyeR, PineColors.LineEyeDark, 3.8f, StrokeJoin.Round)
        drawRoundStroke(PineEmotionPaths.ewMouth, PineColors.MouthDark, 3.6f)
        drawPath(PineEmotionPaths.ewTongue, Color(0xFF84CC16))
        drawPath(PineEmotionPaths.ewTongue, Color(0xFF3F6212), style = Stroke(1.6f))
    }
}

// 18. Scared / Terrified
private fun DrawScope.drawScared(t: Float) {
    val pBody = pinePhase(t, 0.14f)
    val tx = evalKeyframes(pBody, ::pineEaseLinear, listOf(0f to 0f, 0.25f to -2.5f, 0.5f to 2.5f, 0.75f to -2f, 1f to 0f))
    val ty = evalKeyframes(pBody, ::pineEaseLinear, listOf(0f to 0f, 0.25f to 1f, 0.5f to -1f, 0.75f to -1.5f, 1f to 0f))

    drawFloorShadow()
    withTransform({ translate(tx, ty) }) {
        drawPineCrown()
        drawPineBody()
        drawRoundStroke(PineEmotionPaths.scaredBrowL, PineColors.BrowBrown, 3.2f)
        drawRoundStroke(PineEmotionPaths.scaredBrowR, PineColors.BrowBrown, 3.2f)
        drawHumanEye(101f, 144f, 11.5f, 13.5f, 0f, 1f, 2.5f, false, t)
        drawHumanEye(139f, 144f, 11.5f, 13.5f, 0f, 1f, 2.5f, false, t)

        drawRoundRect(Color.White, Offset(103f, 166f), Size(34f, 14f), CornerRadius(6f, 6f))
        drawRoundRect(PineColors.MouthDark, Offset(103f, 166f), Size(34f, 14f), CornerRadius(6f, 6f), style = Stroke(2.2f))
        drawLine(PineColors.MouthDark, Offset(103f, 173f), Offset(137f, 173f), strokeWidth = 1.6f)
        drawLine(PineColors.MouthDark, Offset(112f, 166f), Offset(112f, 180f), strokeWidth = 1.4f)
        drawLine(PineColors.MouthDark, Offset(120f, 166f), Offset(120f, 180f), strokeWidth = 1.4f)
        drawLine(PineColors.MouthDark, Offset(128f, 166f), Offset(128f, 180f), strokeWidth = 1.4f)

        drawArmPath(PineEmotionPaths.scaredArmL)
        drawOpenHand(84f, 138f, -20f)
        drawArmPath(PineEmotionPaths.scaredArmR)
        drawOpenHand(156f, 138f, 20f)
    }
}

// 19. Smug / Mischievous
private fun DrawScope.drawSmug(t: Float) {
    val pBody = pinePhase(t, 2.4f)
    val rot = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 2f, 0.5f to -2f, 1f to 2f))
    val ty = evalKeyframes(pBody, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -3f, 1f to 0f))
    val pRub = pinePhase(t, 0.7f)
    val rubTy = evalKeyframes(pRub, ::pineEaseInOut, listOf(0f to 0f, 0.5f to -3f, 1f to 0f))

    drawFloorShadow()
    withTransform({
        rotate(rot, pivot = PivotBody)
        translate(0f, ty)
    }) {
        drawPineCrown()
        drawPineBody()
        drawHumanEye(101f, 145f, 10f, 11f, 2.5f, 0f, 4.8f, false, t)
        drawHumanEye(139f, 145f, 10f, 11f, 2.5f, 0f, 4.8f, false, t)

        // Half-lidded sly eyelids
        drawPath(PineEmotionPaths.smugLidL, Color(0xFFF59E0B))
        drawPath(PineEmotionPaths.smugLidR, Color(0xFFF59E0B))
        drawLine(PineColors.BrowBrown, Offset(89f, 139f), Offset(113f, 142f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(PineColors.BrowBrown, Offset(127f, 142f), Offset(151f, 139f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawRoundStroke(PineEmotionPaths.smugMouth, PineColors.MouthDark, 3.6f)

        withTransform({ translate(0f, rubTy) }) {
            drawArmPath(PineEmotionPaths.smugArmL)
            drawArmPath(PineEmotionPaths.smugArmR)
            drawHandEllipse(120f, 184f, 12f, 8.5f)
        }
    }
}

// 20. Grateful / Namaste
private fun DrawScope.drawGratefulNamaste(t: Float) {
    val p = pinePhase(t, 2.6f)
    val ty = evalKeyframes(p, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 5f, 1f to 0f))
    val rot = evalKeyframes(p, ::pineEaseInOut, listOf(0f to 0f, 0.5f to 3f, 1f to 0f))
    val auraAlpha = evalKeyframes(p, ::pineEaseInOut, listOf(0f to 0.35f, 0.5f to 0.75f, 1f to 0.35f))
    val auraScale = evalKeyframes(p, ::pineEaseInOut, listOf(0f to 0.95f, 0.5f to 1.06f, 1f to 0.95f))

    // Warm glowing aura behind pineapple
    withTransform({ scale(auraScale, auraScale, pivot = Offset(120f, 145f)) }) {
        drawCircle(brush = PineColors.AuraGrad, radius = 78f, center = Offset(120f, 145f), alpha = auraAlpha)
    }
    drawFloorShadow()
    withTransform({
        translate(0f, ty)
        rotate(rot, pivot = PivotBody)
    }) {
        drawPineCrown()
        drawPineBody()
        drawOval(PineColors.BlushPink.copy(alpha = 0.45f), Offset(81f, 153f), Size(18f, 10f))
        drawOval(PineColors.BlushPink.copy(alpha = 0.45f), Offset(141f, 153f), Size(18f, 10f))
        drawRoundStroke(PineEmotionPaths.namasteEyeL, PineColors.LineEyeDark, 3.6f)
        drawRoundStroke(PineEmotionPaths.namasteEyeR, PineColors.LineEyeDark, 3.6f)
        drawRoundStroke(PineEmotionPaths.namasteMouth, PineColors.MouthDark, 3.2f)

        drawArmPath(PineEmotionPaths.namasteArmL)
        drawArmPath(PineEmotionPaths.namasteArmR)
        // Pressed Namaste Palms
        val palmLBrush = localHandBrush(112f, 162f, 8f, 28f)
        val palmRBrush = localHandBrush(120f, 162f, 8f, 28f)
        drawPath(PineEmotionPaths.namastePalmL, brush = palmLBrush)
        drawPath(PineEmotionPaths.namastePalmL, color = PineColors.BodyOutline, style = Stroke(1.5f))
        drawPath(PineEmotionPaths.namastePalmR, brush = palmRBrush)
        drawPath(PineEmotionPaths.namastePalmR, color = PineColors.BodyOutline, style = Stroke(1.5f))
    }
}
