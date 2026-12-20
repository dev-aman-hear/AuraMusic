-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*

-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn okio.**
-dontwarn okhttp3.**
-dontwarn retrofit2.**

-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

-keep class com.aman.auramusic.online.model.** { *; }
-keep class com.aman.auramusic.online.data.** { *; }
-keep class com.aman.auramusic.online.cache.** { *; }
-keep class com.aman.auramusic.data.model.** { *; }
-keep class com.aman.auramusic.party.** { *; }
-keep class com.aman.auramusic.download.data.** { *; }
-keep class com.aman.auramusic.util.ArtistHelper** { *; }

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }
-dontwarn com.pierfrancescosoffritti.androidyoutubeplayer.**

-keep class org.videolan.** { *; }
-dontwarn org.videolan.**

-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

-keep class com.google.zxing.** { *; }
-keep class com.journeyapps.barcodescanner.** { *; }
-dontwarn com.google.zxing.**
-dontwarn com.journeyapps.barcodescanner.**

-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
