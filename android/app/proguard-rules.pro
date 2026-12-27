# МОТИВ 2.0 release (R8) keep rules.
# ML Kit initializes detectors and native bridges reflectively. Without these rules R8 may remove
# entry points and the app can abort when a detector is first opened from the editor.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_face.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_selfie.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_subject_segmentation.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.firebase.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.firebase.**

# TensorFlow Lite: interpreter and native JNI binding.
-keep class org.tensorflow.lite.** { *; }
-keep class org.tensorflow.lite.gpu.** { *; }
-dontwarn org.tensorflow.lite.**

# LiteRT CompiledModel API and its JNI bridge.
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.litert.**

# Tesseract4Android / Leptonica JNI wrapper.
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-keepclasseswithmembers class * { native <methods>; }
-dontwarn com.googlecode.tesseract.android.**

# Lightweight JSON serialization is done by hand with org.json.
-keep class org.json.** { *; }

# Keep Compose runtime metadata and Kotlin lambdas sane.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions
