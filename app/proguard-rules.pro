# Keep kotlinx.serialization annotations and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.rudyscoggins.intervaltimer.model.**$$serializer { *; }
-keepclassmembers class com.rudyscoggins.intervaltimer.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.rudyscoggins.intervaltimer.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.rudyscoggins.intervaltimer.ota.**$$serializer { *; }
-keepclassmembers class com.rudyscoggins.intervaltimer.ota.** {
    *** Companion;
}
-keepclasseswithmembers class com.rudyscoggins.intervaltimer.ota.** {
    kotlinx.serialization.KSerializer serializer(...);
}
