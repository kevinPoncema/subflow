# Add project specific ProGuard rules here.
# Protect Sherpa-ONNX JNI classes and native callbacks from shrinking/obfuscation.
-keep class com.k2fsa.sherpa.onnx.** { *; }
