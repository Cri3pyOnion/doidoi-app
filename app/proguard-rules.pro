# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.doidoi.reptilelog.** {
    *** Companion;
}
-keepclasseswithmembers class com.doidoi.reptilelog.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.doidoi.reptilelog.**$$serializer { *; }
