# HomePanel ProGuard / R8 rules
-keep class pl.homepanel.app.kiosk.** { *; }
-keep class pl.homepanel.app.updater.** { *; }
-keep class pl.homepanel.app.remote.RemoteWebServer { *; }
-keep class pl.homepanel.app.remote.RemoteWebServer$** { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# AndroidX Security Crypto (EncryptedSharedPreferences / Tink)
-keepclassmembers class * extends com.google.crypto.tink.shaded.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn com.google.errorprone.annotations.**
