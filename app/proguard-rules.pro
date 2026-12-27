# Master DM keeps almost everything default; Compose and AndroidX ship their own rules.
# JSON is read with org.json (part of Android), no reflection is used, so nothing special is needed.
-dontwarn org.slf4j.**
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# youtubedl-android: only init() is used (it unpacks Python and ffmpeg). Keep it and its unzip helpers whole.
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.**
