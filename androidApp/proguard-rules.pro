<<<<<<< Updated upstream
# Play Services Code Scanner (ML Kit internal classes)
-keep class com.google.android.gms.internal.mlkit_code_scanner.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.mlkit.**
=======
# Play Services Code Scanner (ML Kit internal classes)
-keep class com.google.android.gms.internal.mlkit_code_scanner.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.mlkit.**
>>>>>>> Stashed changes
-dontwarn com.google.android.gms.internal.mlkit_code_scanner.**