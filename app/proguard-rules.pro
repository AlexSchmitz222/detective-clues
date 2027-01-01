# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# The source is public, and a crash report must be readable as it arrives: keep names and line numbers.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# The native text recognition looks for fields and methods by their names.
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
