# SnapSize ProGuard / R8 Rules
-keepattributes *Annotation*

# Google Play Billing
-keep class com.android.billingclient.api.** { *; }

# Google Mobile Ads (AdMob)
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.ads.**
