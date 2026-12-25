# kotlinx.serialization: keep generated serializers for catalog models.
-keepclassmembers class games.portsbymaou.core.** { *** Companion; }
-keepclasseswithmembers class games.portsbymaou.core.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class games.portsbymaou.core.**$$serializer { *; }
