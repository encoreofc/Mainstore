# Google sign-in is loaded by name at run time.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# The background download library creates its database by name.
-keep class * extends androidx.room.RoomDatabase { void <init>(); }
