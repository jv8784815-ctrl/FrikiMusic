# FrikiMusic (2026)
# © Josexo — github.com/jv8784815-ctrl
# GPL-3.0 License | Contributors: see git history
# Keep this notice intact (GPL-3.0, sections 4 and 5).
# SPDX-License-Identifier: GPL-3.0-only

-keepattributes Signature
-keepattributes *Annotation*
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }

-keep class com.frikimusic.data.model.** { *; }
-keep class com.frikimusic.data.remote.** { *; }
-keep class com.frikimusic.data.social.** { *; }
-keep class com.frikimusic.data.share.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class com.google.gson.** { *; }

-keep class androidx.media3.** { *; }

 
 
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); *; }
-keep class com.frikimusic.widget.** { <init>(); *; }

-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.schabi.newpipe.extractor.**
-dontwarn com.google.android.gms.**
-dontwarn javax.servlet.**
-dontwarn org.eclipse.jetty.**
-dontwarn java.beans.**
 
 
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

 
-dontwarn kotlin.IgnorableReturnValue
-dontwarn kotlin.MustUseReturnValues
-dontwarn javax.script.**

 
 
 
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

-keep class com.frikimusic.player.rust.RustAudioNative { *; }
