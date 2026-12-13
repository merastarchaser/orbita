# Keep first-party names and line numbers for actionable, privacy-safe diagnostics.
# R8 still optimizes code and shrinks unused AndroidX / Google dependencies.
-keep,allowoptimization class app.orbita.** { *; }
-keepattributes SourceFile,LineNumberTable
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
