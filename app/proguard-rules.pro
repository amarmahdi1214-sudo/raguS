# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the Android SDK proguard-android-optimize.txt file.

# Preserve annotations and generic signatures for Firebase Firestore model mapping
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep @Keep-annotated classes and Firestore data models with no-arg constructors
-keep @androidx.annotation.Keep class * {
    <init>(...);
    *;
}
-keepclassmembers class com.example.data.** {
    <init>(...);
    *;
}
