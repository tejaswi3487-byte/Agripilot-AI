# Keep the JNI bridge and engine classes
-keep class com.smartagrocare.ai.engine.** { *; }
# LiteRT / TensorFlow Lite native
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.litert.**
# llama.cpp JNI
-keepclasseswithmembernames class * { native <methods>; }
