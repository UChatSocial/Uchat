package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFormat
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalUChatColors

private data class HelpGuideArticle(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val keywords: List<String>,
    val steps: List<String>,
    val tip: String? = null
)

private val HELP_CATEGORIES = listOf(
    "All",
    "Getting Started",
    "Chats",
    "Media",
    "Calls",
    "Channels",
    "Privacy",
    "Accounts"
)

private val HELP_ARTICLES = listOf(
    HelpGuideArticle(
        id = "signup_verify",
        category = "Getting Started",
        title = "Create an account & verify email",
        summary = "Register securely with a real email address and a 6-digit verification code.",
        icon = Icons.Filled.AccountCircle,
        keywords = listOf("sign up", "register", "otp", "verification", "email", "code", "temp mail", "disposable", "create account"),
        steps = listOf(
            "Open UChat and tap Create Account (Sign Up).",
            "Enter a permanent email address (temporary or disposable email domains are blocked).",
            "Tap Send Code and check your inbox (or spam folder) for the 6-digit verification code.",
            "Enter the 6-digit code and tap Verify Code.",
            "Choose your unique @username (3–24 lowercase letters, numbers, or underscores), your display name, and a password of at least 6 characters.",
            "Tap Create Account. You will be signed in immediately and receive a welcome message in Service Notification."
        ),
        tip = "Normal login only needs your @username and password—no email code is required when signing back in."
    ),
    HelpGuideArticle(
        id = "forgot_password",
        category = "Getting Started",
        title = "Reset a forgotten password",
        summary = "Recover access to your account using your username and linked email.",
        icon = Icons.Filled.Lock,
        keywords = listOf("forgot password", "reset", "recover", "password", "otp", "locked out", "login"),
        steps = listOf(
            "On the Log In screen, tap Forgot password?",
            "Enter your @username and the exact email address linked to that account.",
            "Tap Send Code. If the username and email match, a 6-digit reset code is emailed to you.",
            "Enter the 6-digit code and tap Verify Code.",
            "Type your new password and confirm it, then tap Update Password.",
            "All older sessions on other devices are logged out automatically. Log in with your new password."
        ),
        tip = "Wait 60 seconds before requesting a new code if it hasn't arrived yet."
    ),
    HelpGuideArticle(
        id = "chats_messaging",
        category = "Chats",
        title = "Chats, replies, reactions & editing",
        summary = "Send messages, reply inline, react with emojis, edit sent texts, and pin chats.",
        icon = Icons.AutoMirrored.Filled.Chat,
        keywords = listOf("chat", "message", "reply", "react", "emoji", "edit", "forward", "star", "pin", "archive", "search", "swipe"),
        steps = listOf(
            "Tap the New Chat button on the Chats tab to find any user by @username or name, or open Saved Messages (You) to store personal notes.",
            "Use the rounded Message bar at the bottom: tap the left emoji icon for stickers and animated emojis, type your message, or tap the paperclip to attach files.",
            "When the input is empty, tap the circular mic button on the right to record a voice note. When typing, it switches to the Send button.",
            "Long-press any message to open the action menu: add a reaction emoji, Reply, Forward, Copy text, Star, Save media, Edit (text sent by you), or Delete.",
            "Swipe left on any conversation in your Chats list to trigger your quick swipe action (archive, mute, pin, or mark read)."
        )
    ),
    HelpGuideArticle(
        id = "delete_messages",
        category = "Chats",
        title = "Delete for Me vs Delete for Everyone",
        summary = "Remove a message only on your phone with a 3-second Undo, or permanently delete it for everyone.",
        icon = Icons.Filled.DeleteOutline,
        keywords = listOf("delete", "remove", "undo", "delete for me", "delete for all", "delete for everyone", "clear", "unsent"),
        steps = listOf(
            "Long-press any message inside a chat and tap Delete message.",
            "If someone else sent the message, you will see Cancel and Delete for me. Choosing Delete for me removes it ONLY from your device and shows a 3-second UNDO bar.",
            "If you sent the message, you will see 3 options: Cancel, Delete for me (clears only on your device with 3-second Undo), and Delete for everyone.",
            "Choosing Delete for everyone permanently deletes the message and its uploaded media from the server and from all participants."
        ),
        tip = "Delete for me stays hidden even after you close and reopen UChat, without affecting the other person's chat."
    ),
    HelpGuideArticle(
        id = "multi_photo_editor",
        category = "Media",
        title = "Send up to 5 photos with crop, rotate, text & drawing",
        summary = "Use the full-screen preview editor to edit, annotate, and caption multiple images at once.",
        icon = Icons.Filled.PhotoLibrary,
        keywords = listOf("photo", "image", "multiple", "5", "crop", "rotate", "draw", "annotation", "text", "caption", "editor", "gallery", "preview"),
        steps = listOf(
            "Tap the paperclip icon in a chat (or image icon in a Channel) and choose Photo.",
            "Select 1 to 5 photos at once from your device gallery using the Android Photo Picker (no storage permission needed).",
            "In the preview editor, tap thumbnails at the bottom to switch between selected photos, tap X on a thumbnail to remove it, or tap + to add more up to 5.",
            "Tap Crop & Rotate (top bar) to rotate 90°, choose an aspect ratio (Free, 1:1, 4:5, 16:9), or drag corner handles to crop precisely. Tap Apply to save.",
            "Tap Aa (Text) to add text overlays—pick a color, toggle the pill background, drag text anywhere on the image, and adjust its size with the slider.",
            "Tap the Pencil icon to draw freely on the photo. Choose ink color, adjust brush thickness, Undo a stroke, or Clear all strokes.",
            "Type an optional caption inside \"Add a caption...\" and tap the Send button. All edits and captions are baked cleanly into each sent photo."
        ),
        tip = "Tap any sent photo or profile picture to open it full screen—pinch to zoom, double-tap to zoom in/out, save to your device, or forward."
    ),
    HelpGuideArticle(
        id = "files_voice_attachments",
        category = "Media",
        title = "Voice notes, documents, audio, location & contacts",
        summary = "Share files safely across chats and save received media to your device.",
        icon = Icons.Filled.Storage,
        keywords = listOf("voice", "mic", "audio", "document", "pdf", "doc", "zip", "location", "gps", "contact", "camera", "save", "download"),
        steps = listOf(
            "Tap the mic icon when the message box is empty to record a voice note. Tap Send to deliver or Cancel to discard.",
            "Tap the paperclip icon to share Photos, Documents (PDF, DOC, PPT, ZIP), Audio files (MP3, FLAC, WAV), current Location, Contacts, or Camera captures.",
            "To save received photos, audio, or documents to your phone, long-press the message and tap Save to device (or tap the Download button in full-screen photo view).",
            "Video/MP4 uploads are disabled in UChat to keep chats fast and lightweight."
        )
    ),
    HelpGuideArticle(
        id = "voice_video_calls",
        category = "Calls",
        title = "Voice & video calls",
        summary = "Make clear audio and video calls right from any direct chat or the Calls tab.",
        icon = Icons.Filled.Call,
        keywords = listOf("call", "voice call", "video call", "ring", "microphone", "camera", "speaker", "mute", "lock screen", "missed"),
        steps = listOf(
            "Open a direct chat and tap the phone icon for a voice call or the video camera icon for a video call.",
            "Grant Microphone (and Camera for video calls) permission when prompted.",
            "During a call you can toggle Mute, Speaker, Video camera, and Switch Camera.",
            "Incoming calls appear even on the lock screen with Answer and Decline actions. Allow notifications and disable battery optimization for UChat if calls are delayed."
        )
    ),
    HelpGuideArticle(
        id = "channels",
        category = "Channels",
        title = "Create, follow & post in Channels",
        summary = "Broadcast updates and captioned photos to unlimited followers.",
        icon = Icons.Filled.Campaign,
        keywords = listOf("channel", "broadcast", "follow", "unfollow", "post", "caption", "verified", "update", "followers"),
        steps = listOf(
            "Open the Channels tab to discover public channels or search by channel name.",
            "Tap Follow on any channel to stay updated. Tap a channel to view posts, react with emojis, or forward updates.",
            "Channel owners can post text updates or tap the image icon to pick up to 5 photos with the full editor (crop, rotate, text, draw, and captions).",
            "Photos with captions appear in a clean unified card with the caption directly beneath the photo, timestamp, and reaction pills below.",
            "Long-press your own channel post to delete it, or tap the channel header to update its avatar and description."
        )
    ),
    HelpGuideArticle(
        id = "groups",
        category = "Chats",
        title = "Create & manage group chats",
        summary = "Chat with multiple friends, add admins, and manage members.",
        icon = Icons.Filled.Group,
        keywords = listOf("group", "members", "admin", "invite", "leave", "group chat"),
        steps = listOf(
            "On the Chats tab, tap the New Chat button and choose New Group.",
            "Select the contacts you want to add, enter a group name, and confirm.",
            "Tap the group title at the top of the chat to view members, shared media, or group controls.",
            "Use @username lookup to find people who have public discoverability enabled."
        )
    ),
    HelpGuideArticle(
        id = "rich_formatting",
        category = "Chats",
        title = "Rich text formatting & links",
        summary = "Style updates with bold, italic, underline, strikethrough, and monospace text.",
        icon = Icons.Filled.TextFormat,
        keywords = listOf("format", "bold", "italic", "underline", "strikethrough", "mono", "code", "toolbar", "style"),
        steps = listOf(
            "Official and Affiliate accounts see a rich-text formatting toolbar above the message and channel composer.",
            "Highlight text or tap Bold, Italic, Underline, Strikethrough, or Monospace buttons to wrap formatting tags cleanly.",
            "Before sending a privileged message, a quick preview dialog lets you review the formatted result before confirming.",
            "Links in messages are automatically styled so readers can identify them easily."
        )
    ),
    HelpGuideArticle(
        id = "privacy_security",
        category = "Privacy",
        title = "Privacy controls, App Lock & encryption",
        summary = "Control who sees your profile details and protect chats on your device.",
        icon = Icons.Filled.Lock,
        keywords = listOf("privacy", "last seen", "online", "birthday", "about", "profile photo", "read receipts", "discoverable", "block", "app lock", "pin", "encryption", "e2ee"),
        steps = listOf(
            "Go to Settings → Privacy to toggle Last Seen, Online status, About/Bio, Profile Photo, Birthday, Read Receipts, and Public Discoverability.",
            "To block someone, open their chat → tap their name at the top → Block User. Blocked users can no longer message you.",
            "Enable App Lock inside Settings → Security to protect UChat with a lock when opening the app.",
            "Direct chats use end-to-end encryption keys automatically published for supported conversations.",
            "Your email, IP address, and device details are never displayed on your public profile."
        )
    ),
    HelpGuideArticle(
        id = "accounts_backup",
        category = "Accounts",
        title = "Multiple accounts, backup & storage",
        summary = "Switch between accounts and keep encrypted backups safely in your Google Drive.",
        icon = Icons.Filled.Storage,
        keywords = listOf("account", "switch", "logout", "sign out", "backup", "google drive", "restore", "storage", "cache", "space"),
        steps = listOf(
            "Open Settings to add or switch between up to 5 saved accounts on the same device.",
            "Use Settings → Storage & Backup to connect Google Drive AppData backup and keep your chat history protected.",
            "To free space, clear cached media without deleting your account.",
            "When signing out, you can sign out of the current account or sign out of all accounts at once."
        )
    ),
    HelpGuideArticle(
        id = "affiliate_official",
        category = "Accounts",
        title = "Verified, Affiliate & Service Notification accounts",
        summary = "Understand blue badges, reply controls, and official alerts.",
        icon = Icons.Filled.Verified,
        keywords = listOf("affiliate", "verified", "blue tick", "badge", "no one can reply", "service notification", "official", "login alert"),
        steps = listOf(
            "Blue badges mark verified Official, Affiliate, and Service Notification accounts.",
            "Affiliate accounts can receive messages and replies from anyone until they turn ON \"No one can reply\" in their settings.",
            "When \"No one can reply\" is turned ON, other users can read messages from that affiliate account but cannot reply until it is turned back OFF.",
            "Service Notification delivers important security messages such as welcome notices, password reset alerts, and new login details."
        )
    ),
    HelpGuideArticle(
        id = "notifications_tips",
        category = "Accounts",
        title = "Notifications & troubleshooting",
        summary = "Fix delayed messages or missing call alerts.",
        icon = Icons.Filled.Notifications,
        keywords = listOf("notification", "alert", "ringtone", "sound", "battery", "delayed", "background", "fix", "not working"),
        steps = listOf(
            "Open Settings → Notifications to toggle message, group, and call alerts and pick your ringtone.",
            "Grant Notification permission on Android 13+ when prompted so messages and calls appear instantly.",
            "If alerts stop when UChat is closed, allow unrestricted background battery usage for UChat in Android App Info → Battery.",
            "If an image fails to load, check your internet connection and tap back/reopen the image."
        )
    ),
    HelpGuideArticle(
        id = "report_support",
        category = "Privacy",
        title = "Report a problem or contact support",
        summary = "Get direct help from the UChat team or report abusive behavior.",
        icon = Icons.Filled.BugReport,
        keywords = listOf("report", "problem", "bug", "abuse", "spam", "support", "contact", "email", "help"),
        steps = listOf(
            "Go to Settings → Help & Legal → Report a Problem to send feedback or bug details directly inside the app.",
            "To report a specific account, open their profile or chat options and choose Report.",
            "For direct assistance, email services.uchat@gmail.com from Help & Legal → Contact Us."
        )
    )
)

@Composable
fun HelpCenterScreen(
    onBack: () -> Unit,
    onOpenReportProblem: () -> Unit,
    onContactSupport: () -> Unit
) {
    BackHandler(onBack = onBack)

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extended = LocalUChatColors.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var expandedId by remember { mutableStateOf<String?>(HELP_ARTICLES.first().id) }

    val filteredArticles = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        HELP_ARTICLES
            .filter { article ->
                selectedCategory == "All" || article.category == selectedCategory
            }
            .mapNotNull { article ->
                if (tokens.isEmpty()) {
                    article to 0
                } else {
                    val titleLow = article.title.lowercase()
                    val summaryLow = article.summary.lowercase()
                    val categoryLow = article.category.lowercase()
                    val stepsLow = article.steps.joinToString(" ").lowercase()
                    val keywordsLow = article.keywords.joinToString(" ").lowercase()
                    var score = 0
                    tokens.forEach { t ->
                        when {
                            titleLow.contains(t) -> score += 10
                            keywordsLow.contains(t) -> score += 7
                            categoryLow.contains(t) -> score += 5
                            summaryLow.contains(t) -> score += 4
                            stepsLow.contains(t) -> score += 2
                        }
                    }
                    // Include exact or strongly related matches
                    if (score > 0) article to score else null
                }
            }
            .sortedWith(
                compareByDescending<Pair<HelpGuideArticle, Int>> { it.second }
                    .thenBy { HELP_ARTICLES.indexOf(it.first) }
            )
            .map { it.first }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("help_center_full_page")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (!extended.isDarkTheme) 2.dp else 0.dp
            ) {
                Column(modifier = Modifier.padding(top = statusBarTop)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("help_center_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back from Help Centre"
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Help Centre",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Step-by-step guides for every UChat feature",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search help (e.g. delete, crop, password, channel)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("help_center_clear_search")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                            .testTag("help_center_search_input")
                    )

                    // Category chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HELP_CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("help_cat_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                    HorizontalDivider(color = extended.divider)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = navBarBottom + 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            "${filteredArticles.size} guide${if (filteredArticles.size == 1) "" else "s"} • Tap any topic for step-by-step instructions"
                        } else {
                            "${filteredArticles.size} matching or related result${if (filteredArticles.size == 1) "" else "s"} for \"${searchQuery.trim()}\""
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (filteredArticles.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No matching guides found",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Try searching another word like \"photo\", \"delete\", \"OTP\", \"call\", or \"channel\", or reach out to support below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredArticles, key = { it.id }) { article ->
                        val isExpanded = searchQuery.isNotBlank() || expandedId == article.id
                        HelpGuideCard(
                            article = article,
                            expanded = isExpanded,
                            onToggle = {
                                expandedId = if (expandedId == article.id) null else article.id
                            }
                        )
                    }
                }

                // Quick Support Footer Card
                item {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Still need help?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Report a bug right inside UChat or email our support team directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onOpenReportProblem)
                                        .testTag("help_center_report_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.BugReport,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Report Issue",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onContactSupport)
                                        .testTag("help_center_email_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Email,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Email Support",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpGuideCard(
    article: HelpGuideArticle,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .testTag("help_article_${article.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = article.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                    Spacer(Modifier.height(2.dp))
                    article.steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (!article.tip.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = "Tip: ${article.tip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
