# USSD Ninja release shrink/obfuscation rules

# Room
-keep class androidx.room.** { *; }
-dontwarn androidx.room.paging.**

# Kotlin coroutines / reflection used by some libs
-dontwarn kotlinx.coroutines.**

# Tink (used by androidx.security EncryptedSharedPreferences) relies on reflection
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Biometric
-keep class androidx.biometric.** { *; }

# Keep our AccessibilityService + Service by name (also referenced from the manifest)
-keep class com.ussdninja.UssdAccessibilityService { *; }
-keep class com.ussdninja.RunnerService { *; }

# Keep data/entity classes used by Room reflectively
-keep class com.ussdninja.NumberEntity { *; }
