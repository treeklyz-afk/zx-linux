# Keep Apache Commons Compress classes used by offline Ubuntu rootfs extraction
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.apache.commons.compress.**
-keepattributes *Annotation*
