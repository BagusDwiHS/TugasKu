# Model Firestore diakses lewat refleksi, jangan di-obfuscate.
-keep class com.ma.tugasku.Task { *; }

# Firebase
-keepattributes Signature
-keepattributes *Annotation*
