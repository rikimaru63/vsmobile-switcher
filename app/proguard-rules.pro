# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class jp.local.vsmobileswitcher.model.**$$serializer { *; }
-keepclassmembers class jp.local.vsmobileswitcher.model.** {
    *** Companion;
}
-keepclasseswithmembers class jp.local.vsmobileswitcher.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
