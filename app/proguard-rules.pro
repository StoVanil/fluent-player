# Kotlin metadata & coroutines
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault,Exceptions
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.zennmn.fluentplayer.**$$serializer { *; }
-keepclassmembers class io.github.zennmn.fluentplayer.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.zennmn.fluentplayer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class io.github.zennmn.fluentplayer.core.CachedOnlineLyric { *; }
-keep class io.github.zennmn.fluentplayer.core.CachedOnlineLyric$** { *; }
-keep class io.github.zennmn.lyrickt.** { *; }

# JNI / Native audio bridge
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class io.github.zennmn.fluentplayer.service.FluentNativeAudioBridge { *; }
-keep class com.dokar.quickjs.** { *; }
-keep class io.github.zennmn.fluentplayer.service.ScriptSourceSandboxService { *; }
-keep class io.github.zennmn.fluentplayer.widget.FluentMusicWidgetProvider { *; }
-keep class io.github.zennmn.fluentplayer.widget.FluentMusicDarkWidgetProvider { *; }

# Compose / Microsoft Fluent UI / Haze / BlurView / Media3
-keep class com.microsoft.fluentui.** { *; }
-keep class eightbitlab.com.blurview.** { *; }
-keep class dev.chrisbanes.haze.** { *; }
-keep class androidx.media3.** { *; }
-keep class io.github.zennmn.fluentplayer.service.PlaybackService { *; }
-keep class io.github.zennmn.fluentplayer.CrashSafeModeActivity { *; }
-keep class io.github.zennmn.fluentplayer.MainActivity { *; }
-keep class io.github.zennmn.fluentplayer.FluentPlayerApplication { *; }

# Optional third-party warnings
-dontwarn kotlinx.parcelize.**
-dontwarn eightbitlab.com.blurview.**
-dontwarn org.bouncycastle.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
