-keepattributes Signature
-keepattributes *Annotation*
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }

-keep class com.frikimusic.data.model.** { *; }
-keep class com.frikimusic.data.remote.** { *; }
# Friki Auth and social DTOs are read reflectively by Gson in release builds.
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

# Motor de audio de alta calidad (Rust): JNI busca estos métodos por nombre.
-keep class com.frikimusic.player.rust.RustAudioNative { *; }
