# jHDF laadt filters en berichttypes deels via reflectie/ServiceLoader.
-keep class io.jhdf.** { *; }
-dontwarn io.jhdf.**
-dontwarn org.slf4j.**
-dontwarn net.jpountz.**
-dontwarn com.ning.compress.**
-dontwarn org.apache.commons.lang3.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class io.github.wouter075.zwerk.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
