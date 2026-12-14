# Kotlin serialization: generated serializers are looked up by reflection.
-keep class kotlinx.serialization.** { *; }
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# The @Serializable models in this package, and their generated $serializer companions.
-keep class com.youssef.sitara.data.api.** { *; }
-keepclassmembers class com.youssef.sitara.data.api.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Coil
-keep class coil3.** { *; }
