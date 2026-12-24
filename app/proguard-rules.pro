# UChat R8 / ProGuard Rules for Play Store Release & Compact APK Builds

# Preserve line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep WebRTC native JNI classes and callbacks (stream-webrtc-android)
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Keep Room database, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# Keep Android entry points (Activities, Services, BroadcastReceivers, Providers)
-keep class com.example.MainActivity { *; }
-keep class com.example.service.** { *; }
-keep class com.example.data.update.** { *; }

# Keep CameraX & ZXing
-keep class androidx.camera.** { *; }
-keep class com.google.zxing.** { *; }

# Keep OkHttp / Okio / Conscrypt optional warnings quiet
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep Coil GIF / ImageDecoder classes
-keep class coil.decode.** { *; }
-keep class coil.drawable.** { *; }

# Keep Kotlin Coroutines & DataStore
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Keep Emoji picker models and special emoji types under release R8
-keep class com.example.ui.components.EmojiEntry { *; }
-keep class com.example.ui.components.EmojiCategory { *; }
-keep class com.example.ui.components.SpecialEmojiDef { *; }
-keep class com.example.ui.components.SpecialEmojiKind { *; }
-keep class com.example.ui.components.TrayPageSpec { *; }
