# yt-dlp results are read by name through JSON, so these must keep their fields.
-keep class com.yausername.** { *; }
-keepclassmembers class * { @com.fasterxml.jackson.annotation.* *; }
-dontwarn **
