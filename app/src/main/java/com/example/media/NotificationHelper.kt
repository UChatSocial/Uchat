package com.example.media

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.CallRecord
import com.example.service.UChatRealtimeService
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.absoluteValue

object NotificationHelper {
    const val CHANNEL_MESSAGES = "uchat_messages_v2"
    const val CHANNEL_CALLS = "uchat_calls_v4"
    const val CHANNEL_ONGOING_CALL = "uchat_ongoing_call_v2"
    const val CHANNEL_SERVICE = "uchat_realtime_service_v1"
    const val CHANNEL_BACKUP_PROGRESS = "uchat_backup_progress_v1"
    const val CHANNEL_BACKUP_ALERTS = "uchat_backup_alerts_v1"
    const val CHANNEL_UPDATE_PROGRESS = "uchat_update_progress_v1"
    const val CHANNEL_UPDATE_ALERTS = "uchat_update_alerts_v1"

    const val GROUP_MESSAGES = "uchat_messages_group"
    const val ID_SERVICE = 1001
    const val ID_MESSAGES_SUMMARY = 1002
    const val ID_ONGOING_CALL = 1003
    const val ID_BACKUP_PROGRESS = 1010
    const val ID_BACKUP_RESULT = 1011
    const val ID_UPDATE_ALERT = 1020
    const val ID_UPDATE_PROGRESS = 1021

    const val EXTRA_CONVERSATION_ID = "extra_uchat_conversation_id"
    const val EXTRA_CALL_ID = "extra_uchat_call_id"
    const val EXTRA_ACCEPT_CALL_ID = "extra_uchat_accept_call_id"
    const val EXTRA_REOPEN_CALL = "extra_uchat_reopen_call"
    const val KEY_TEXT_REPLY = "key_uchat_text_reply"

    private const val WHATSAPP_GREEN = 0xFF1EA952.toInt()
    private const val UCHAT_GREEN = 0xFF25D366.toInt()

    @Volatile
    private var cachedGreenCallBitmap: Bitmap? = null

    private data class StackedMessage(
        val messageId: String,
        val senderName: String,
        val text: String,
        val timestampMs: Long,
        val isFromMe: Boolean = false
    )

    private val stackedByConversation = ConcurrentHashMap<String, MutableList<StackedMessage>>()
    private val convTitleById = ConcurrentHashMap<String, String>()
    private val convAllowReplyById = ConcurrentHashMap<String, Boolean>()

    fun getGreenPhoneLargeIcon(context: Context): Bitmap {
        cachedGreenCallBitmap?.let { return it }
        val size = 144
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                size.toFloat(),
                0xFF2EE66B.toInt(),
                0xFF18A94B.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        val radius = size * 0.24f
        canvas.drawRoundRect(RectF(4f, 4f, size - 4f, size - 4f), radius, radius, bgPaint)

        val phoneDrawable = ContextCompat.getDrawable(context, R.drawable.ic_stat_call)?.mutate()
        if (phoneDrawable != null) {
            val pad = (size * 0.24f).toInt()
            phoneDrawable.setTint(0xFFFFFFFF.toInt())
            phoneDrawable.setBounds(pad, pad, size - pad, size - pad)
            phoneDrawable.draw(canvas)
        }
        cachedGreenCallBitmap = bmp
        return bmp
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val messageChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming chat messages, stacked replies, and alerts"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 90, 180)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            setSound(
                soundUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen and top status bar banner alerts for incoming voice and video calls"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
            val ringUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            setSound(
                ringUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val ongoingCallChannel = NotificationChannel(
            CHANNEL_ONGOING_CALL,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Status bar green call icon, live call timer, and quick return to active calls"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "Realtime Connection",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps UChat connected for instant messages and screen-off calls"
            setShowBadge(false)
        }

        val backupProgressChannel = NotificationChannel(
            CHANNEL_BACKUP_PROGRESS,
            "Backup Progress",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live status bar progress while backing up or restoring chats"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val backupAlertChannel = NotificationChannel(
            CHANNEL_BACKUP_ALERTS,
            "Backup Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when Google Drive backup or restore finishes or fails"
            setShowBadge(true)
        }

        val updateProgressChannel = NotificationChannel(
            CHANNEL_UPDATE_PROGRESS,
            "Update Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live status bar progress while downloading UChat updates"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val updateAlertChannel = NotificationChannel(
            CHANNEL_UPDATE_ALERTS,
            "App Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Push alerts when a new UChat update is available or ready to install"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        manager.createNotificationChannel(messageChannel)
        manager.createNotificationChannel(callChannel)
        manager.createNotificationChannel(ongoingCallChannel)
        manager.createNotificationChannel(serviceChannel)
        manager.createNotificationChannel(backupProgressChannel)
        manager.createNotificationChannel(backupAlertChannel)
        manager.createNotificationChannel(updateProgressChannel)
        manager.createNotificationChannel(updateAlertChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildBackgroundServiceNotification(context: Context): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            ID_SERVICE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("UChat")
            .setContentText("Connected for real-time messages and calls")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .build()
    }

    fun notifyIncomingMessage(
        context: Context,
        conversationId: String,
        senderName: String,
        messageText: String,
        isGroup: Boolean = false,
        conversationTitle: String? = null,
        soundEnabled: Boolean = true,
        messageId: String = "",
        timestampMs: Long = System.currentTimeMillis(),
        allowReply: Boolean = true
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val cleanSender = senderName.ifBlank { "UChat" }
        val cleanText = messageText.ifBlank { "New message" }
        val effectiveTitle = if (isGroup && !conversationTitle.isNullOrBlank()) conversationTitle else cleanSender

        convTitleById[conversationId] = effectiveTitle
        convAllowReplyById[conversationId] = allowReply

        val entry = StackedMessage(
            messageId = messageId.ifBlank { "${timestampMs}_${cleanText.hashCode()}" },
            senderName = cleanSender,
            text = cleanText,
            timestampMs = timestampMs,
            isFromMe = false
        )

        val stack = stackedByConversation.computeIfAbsent(conversationId) { mutableListOf() }
        synchronized(stack) {
            if (stack.none { it.messageId == entry.messageId }) {
                stack.add(entry)
                while (stack.size > 10) {
                    stack.removeAt(0)
                }
            }
        }

        postConversationNotification(
            context = context,
            conversationId = conversationId,
            isGroup = isGroup,
            soundEnabled = soundEnabled,
            silentUpdate = false
        )
        updateGroupSummaryNotification(context)
    }

    fun appendLocalReplyToNotification(
        context: Context,
        conversationId: String,
        replyText: String
    ) {
        // Like WhatsApp: clear the conversation's unread notification right after sending an inline reply
        clearConversationNotification(context, conversationId)
    }

    fun clearConversationNotification(context: Context, conversationId: String) {
        if (conversationId.isBlank()) return
        stackedByConversation.remove(conversationId)
        convTitleById.remove(conversationId)
        convAllowReplyById.remove(conversationId)
        val notifId = conversationNotificationId(conversationId)
        runCatching {
            NotificationManagerCompat.from(context).cancel(notifId)
        }
        updateGroupSummaryNotification(context)
    }

    fun clearAllMessageNotifications(context: Context) {
        val ids = stackedByConversation.keys.toList()
        stackedByConversation.clear()
        convTitleById.clear()
        convAllowReplyById.clear()
        runCatching {
            val nm = NotificationManagerCompat.from(context)
            ids.forEach { nm.cancel(conversationNotificationId(it)) }
            nm.cancel(ID_MESSAGES_SUMMARY)
        }
    }

    private fun postConversationNotification(
        context: Context,
        conversationId: String,
        isGroup: Boolean,
        soundEnabled: Boolean,
        silentUpdate: Boolean
    ) {
        val stackSnapshot = stackedByConversation[conversationId]?.let { list ->
            synchronized(list) { list.toList() }
        } ?: return
        if (stackSnapshot.isEmpty()) return

        val notifId = conversationNotificationId(conversationId)
        val title = convTitleById[conversationId] ?: stackSnapshot.last().senderName
        val allowReply = convAllowReplyById[conversationId] ?: true

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mePerson = Person.Builder().setName("You").build()
        val style = NotificationCompat.MessagingStyle(mePerson)
        if (isGroup) {
            style.isGroupConversation = true
            style.conversationTitle = title
        } else {
            style.isGroupConversation = false
        }
        stackSnapshot.forEach { msg ->
            val person = if (msg.isFromMe) {
                mePerson
            } else {
                Person.Builder().setName(msg.senderName).build()
            }
            style.addMessage(msg.text, msg.timestampMs, person)
        }

        // Action 1: Mark as read
        val markReadIntent = Intent(context, UChatRealtimeService::class.java).apply {
            action = UChatRealtimeService.ACTION_MARK_AS_READ
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        val markReadPi = PendingIntent.getService(
            context,
            notifId + 21000,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val markReadAction = NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_monochrome,
            "Mark as read",
            markReadPi
        )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle(title)
            .setContentText(stackSnapshot.last().text)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setNumber(stackSnapshot.size)
            .setGroup(GROUP_MESSAGES)
            .setContentIntent(contentPi)
            .setWhen(stackSnapshot.last().timestampMs)
            .setShowWhen(true)
            .addAction(markReadAction)

        // Action 2: Inline Reply (RemoteInput — FLAG_MUTABLE required by Android 12+)
        if (allowReply) {
            val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
                .setLabel("Reply to $title")
                .build()
            val replyIntent = Intent(context, UChatRealtimeService::class.java).apply {
                action = UChatRealtimeService.ACTION_INLINE_REPLY
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
            val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPi = PendingIntent.getService(
                context,
                notifId + 31000,
                replyIntent,
                replyFlags
            )
            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_launcher_monochrome,
                "Reply",
                replyPi
            )
                .addRemoteInput(remoteInput)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .setAllowGeneratedReplies(true)
                .setShowsUserInterface(false)
                .build()
            builder.addAction(replyAction)
        }

        if (!soundEnabled || silentUpdate) {
            builder.setSilent(true)
        } else {
            builder.setDefaults(NotificationCompat.DEFAULT_LIGHTS)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    private fun updateGroupSummaryNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        val activeEntries = stackedByConversation.entries.mapNotNull { (convId, list) ->
            val snap = synchronized(list) { list.toList() }
            if (snap.isEmpty()) null else Triple(convId, convTitleById[convId] ?: snap.last().senderName, snap)
        }
        val nm = NotificationManagerCompat.from(context)
        if (activeEntries.size < 2) {
            runCatching { nm.cancel(ID_MESSAGES_SUMMARY) }
            return
        }

        val totalMessages = activeEntries.sumOf { it.third.size }
        val totalChats = activeEntries.size
        val summaryText = "$totalMessages messages from $totalChats chats"

        val inbox = NotificationCompat.InboxStyle()
            .setBigContentTitle("UChat")
            .setSummaryText(summaryText)

        activeEntries
            .sortedByDescending { it.third.last().timestampMs }
            .take(6)
            .forEach { (_, title, msgs) ->
                val latest = msgs.last()
                inbox.addLine("$title: ${latest.text}")
            }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            ID_MESSAGES_SUMMARY,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryNotif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle("UChat")
            .setContentText(summaryText)
            .setStyle(inbox)
            .setNumber(totalMessages)
            .setGroup(GROUP_MESSAGES)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .build()

        runCatching { nm.notify(ID_MESSAGES_SUMMARY, summaryNotif) }
    }

    fun notifyIncomingCall(
        context: Context,
        callId: String,
        callerName: String,
        callerUsername: String,
        callType: String = "audio",
        soundEnabled: Boolean = true
    ) {
        ensureChannels(context)

        val notifId = callNotificationId(callId)
        val isVideo = callType.equals("video", ignoreCase = true)
        val label = if (isVideo) "Incoming video call" else "Incoming voice call"
        val displayCaller = callerName.ifBlank {
            callerUsername.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "UChat User"
        }

        val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            notifId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_ACCEPT_CALL_ID, callId)
        }
        val acceptPi = PendingIntent.getActivity(
            context,
            notifId + 1,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, UChatRealtimeService::class.java).apply {
            action = UChatRealtimeService.ACTION_DECLINE_CALL
            putExtra(EXTRA_CALL_ID, callId)
        }
        val declinePi = PendingIntent.getService(
            context,
            notifId + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val greenIconBmp = getGreenPhoneLargeIcon(context)
        val callerPerson = Person.Builder()
            .setName(displayCaller)
            .setIcon(IconCompat.createWithBitmap(greenIconBmp))
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forIncomingCall(
            callerPerson,
            declinePi,
            acceptPi
        ).setIsVideo(isVideo)

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setLargeIcon(greenIconBmp)
            .setColor(WHATSAPP_GREEN)
            .setContentTitle(displayCaller)
            .setContentText(label)
            .setStyle(callStyle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(CallRecord.RING_TIMEOUT_MS)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)

        if (!soundEnabled) {
            builder.setSilent(true)
        }

        val notification = builder.build().apply {
            flags = flags or Notification.FLAG_INSISTENT
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    fun buildOngoingCallNotification(
        context: Context,
        callId: String,
        peerName: String,
        callType: String = "audio",
        isConnected: Boolean,
        connectedSinceMs: Long
    ): Notification {
        ensureChannels(context)

        val isVideo = callType.equals("video", ignoreCase = true)
        val displayPeer = peerName.ifBlank { "UChat Call" }

        val reopenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_REOPEN_CALL, true)
        }
        val reopenPi = PendingIntent.getActivity(
            context,
            ID_ONGOING_CALL,
            reopenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangupIntent = Intent(context, UChatRealtimeService::class.java).apply {
            action = UChatRealtimeService.ACTION_END_CALL
            putExtra(EXTRA_CALL_ID, callId)
        }
        val hangupPi = PendingIntent.getService(
            context,
            ID_ONGOING_CALL + 1,
            hangupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val greenIconBmp = getGreenPhoneLargeIcon(context)
        val peerPerson = Person.Builder()
            .setName(displayPeer)
            .setIcon(IconCompat.createWithBitmap(greenIconBmp))
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forOngoingCall(peerPerson, hangupPi)
            .setIsVideo(isVideo)

        val statusText = if (isConnected) {
            if (isVideo) "Current video call" else "Current voice call"
        } else {
            "Calling…"
        }

        val effectiveWhen = if (connectedSinceMs > 0L) connectedSinceMs else System.currentTimeMillis()
        val promotedExtras = Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING_CALL)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setLargeIcon(greenIconBmp)
            .setColor(WHATSAPP_GREEN)
            .setContentTitle(displayPeer)
            .setContentText(statusText)
            .setStyle(callStyle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setWhen(effectiveWhen)
            .setUsesChronometer(isConnected)
            .setShowWhen(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addExtras(promotedExtras)
            .setContentIntent(reopenPi)

        return builder.build()
    }

    fun showOngoingCallNotification(
        context: Context,
        callId: String,
        peerName: String,
        callType: String = "audio",
        isConnected: Boolean,
        connectedSinceMs: Long
    ) {
        ensureChannels(context)
        val notification = buildOngoingCallNotification(
            context = context,
            callId = callId,
            peerName = peerName,
            callType = callType,
            isConnected = isConnected,
            connectedSinceMs = connectedSinceMs
        )
        // Promote UChatRealtimeService foreground notification to CallStyle.forOngoingCall
        // so Android 12+ / ColorOS / Realme UI / OneUI displays the green status bar call pill & icon!
        UChatRealtimeService.startOngoingCallForeground(
            context = context,
            callId = callId,
            peerName = peerName,
            callType = callType,
            isConnected = isConnected,
            connectedSinceMs = connectedSinceMs
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_SERVICE, notification)
        }
    }

    fun cancelOngoingCallNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ID_ONGOING_CALL)
        }
        UChatRealtimeService.stopOngoingCallForeground(context)
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(callNotificationId(callId))
        }
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showBackupProgress(
        context: Context,
        isRestore: Boolean,
        statusLabel: String,
        progress: Float
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val pct = (progress.coerceIn(0f, 1f) * 100f).toInt()
        val indeterminate = pct <= 0
        val title = if (isRestore) "Restoring messages" else "Backing up messages"
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle(title)
            .setContentText(statusLabel.ifBlank { if (isRestore) "Restoring from Google Drive..." else "Backing up to Google Drive..." })
            .setSubText(if (indeterminate) null else "$pct%")
            .setProgress(100, pct, indeterminate)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openAppPendingIntent(context, ID_BACKUP_PROGRESS))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_BACKUP_PROGRESS, notification)
        }
    }

    fun cancelBackupProgress(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ID_BACKUP_PROGRESS)
        }
    }

    fun showBackupCompleted(
        context: Context,
        isRestore: Boolean,
        summaryText: String
    ) {
        cancelBackupProgress(context)
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = if (isRestore) "Restore complete" else "Chat backup complete"
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle(title)
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent(context, ID_BACKUP_RESULT))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_BACKUP_RESULT, notification)
        }
    }

    fun showBackupFailed(
        context: Context,
        isRestore: Boolean,
        errorMessage: String
    ) {
        cancelBackupProgress(context)
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = if (isRestore) "Restore couldn't finish" else "Backup couldn't finish"
        val text = errorMessage.ifBlank { "Tap to open UChat and try again." }.take(180)
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent(context, ID_BACKUP_RESULT))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_BACKUP_RESULT, notification)
        }
    }

    fun showUpdateAvailable(
        context: Context,
        versionLabel: String,
        releaseNotes: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val summary = releaseNotes?.trim()?.takeIf { it.isNotBlank() }?.lineSequence()?.firstOrNull()?.take(120)
        val body = if (!summary.isNullOrBlank()) {
            "$versionLabel is available — $summary"
        } else {
            "$versionLabel is available. Tap to update UChat."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle("UChat update available")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, ID_UPDATE_ALERT))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_UPDATE_ALERT, notification)
        }
    }

    fun showUpdateDownloadProgress(
        context: Context,
        versionLabel: String,
        progress: Float,
        downloadedText: String,
        totalText: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val pct = (progress.coerceIn(0f, 1f) * 100f).toInt()
        val indeterminate = pct <= 0
        val detail = if (totalText.isNotBlank()) {
            "$versionLabel • $downloadedText / $totalText"
        } else {
            "$versionLabel • Downloading..."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle("Downloading UChat update")
            .setContentText(detail)
            .setSubText(if (indeterminate) null else "$pct%")
            .setProgress(100, pct, indeterminate)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openAppPendingIntent(context, ID_UPDATE_PROGRESS))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_UPDATE_PROGRESS, notification)
        }
    }

    fun cancelUpdateProgress(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ID_UPDATE_PROGRESS)
        }
    }

    fun showUpdateReadyToInstall(
        context: Context,
        versionLabel: String
    ) {
        cancelUpdateProgress(context)
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val body = "$versionLabel downloaded. Tap to install in place."
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle("Update ready to install")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, ID_UPDATE_ALERT))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_UPDATE_ALERT, notification)
        }
    }

    fun showUpdateFailed(
        context: Context,
        errorMessage: String
    ) {
        cancelUpdateProgress(context)
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val text = errorMessage.ifBlank { "Tap to retry downloading the update." }.take(160)
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(UCHAT_GREEN)
            .setContentTitle("Update couldn't finish")
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent(context, ID_UPDATE_ALERT))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_UPDATE_ALERT, notification)
        }
    }

    private fun conversationNotificationId(conversationId: String): Int =
        20_000 + (conversationId.hashCode().absoluteValue % 20_000)

    private fun callNotificationId(callId: String): Int =
        50_000 + (callId.hashCode().absoluteValue % 20_000)
}
