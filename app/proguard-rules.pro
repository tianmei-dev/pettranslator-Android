# EncryptedSharedPreferences / Tink (security-crypto).
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }

# WeChat OpenSDK callback Activity must keep its exact class name.
-keep class com.example.pettranslator.wxapi.WXEntryActivity { *; }
-keep class com.tencent.mm.opensdk.** { *; }
-keep class com.tencent.wxop.** { *; }
-keep class com.tencent.mm.sdk.** { *; }

# Keep Umeng's repackaged APIs and APM's JNI classes if telemetry is enabled in an obfuscated build.
# The APM AAR supplies the com.umeng and com.efs consumer rules.
-keep class org.repackage.** { *; }
-keep class com.uc.crashsdk.** { *; }
