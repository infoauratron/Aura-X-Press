# Keep the methods the web app calls through window.EduWandNative
-keepclassmembers class com.auratron.eduwand.NativeBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.whatsapp.otp.** { *; }
