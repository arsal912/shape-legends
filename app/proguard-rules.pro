# kotlinx.serialization: keep generated serializers for @Serializable classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.zunogen.shapelegends.**$$serializer { *; }
-keepclassmembers class com.zunogen.shapelegends.** {
    *** Companion;
}
-keepclasseswithmembers class com.zunogen.shapelegends.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Navigation type-safe routes are @Serializable objects/classes.
-keep class com.zunogen.shapelegends.nav.** { *; }

# play:review-ktx references an annotation that is not shipped (compile-time only).
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
