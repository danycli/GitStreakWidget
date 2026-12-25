# Readable stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Tink (behind EncryptedSharedPreferences) refers to annotations that are not part of the app.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
