# Keep JavascriptInterface bridges used in Auth, API Inspector, and Headless DOM Scraper
-keepattributes *Annotation*
-keepclassmembers class dev.community.dionative.data.remote.** {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class dev.community.dionative.ui.** {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Kotlinx Serialization DTOs
-keep,includedescriptorclasses class dev.community.dionative.data.remote.**$$serializer { *; }
-keepclassmembers class dev.community.dionative.data.remote.** {
    *** Companion;
}

# Compile-time annotations referenced by Tink (androidx.security:security-crypto)
-dontwarn com.google.errorprone.annotations.**
