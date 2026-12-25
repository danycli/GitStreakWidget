# Readable stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Tink (behind EncryptedSharedPreferences) refers to annotations that are not part of the app.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# WorkManager creates these by name through their empty constructor. Its own rules keep only the
# classes, and since AGP 9 that no longer includes the constructor: the app crashed on start.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
