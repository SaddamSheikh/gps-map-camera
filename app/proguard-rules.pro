# OSMdroid
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# OpenLocationCode
-keep class com.google.openlocationcode.** { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
