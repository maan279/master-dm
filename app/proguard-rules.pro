# Master DM keeps almost everything default; Compose and AndroidX ship their own rules.
# JSON is read with org.json (part of Android), no reflection is used, so nothing special is needed.
-dontwarn org.slf4j.**
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
