# The lab build only. TensorFlow Lite calls back into its Java classes from native code.
-keep class org.tensorflow.lite.** { *; }
