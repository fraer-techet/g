-keep class com.space.gallery.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
