-keep class com.example.modultabular.** { *; }
-keep public class * extends android.app.Activity

-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

-keep class kotlin.collections.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class androidx.startup.** { *; }
-keep class androidx.emoji2.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod