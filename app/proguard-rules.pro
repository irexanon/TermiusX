# TermiusX ProGuard / R8 Keep Rules

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations

# JSch (mwiede fork) uses reflection for crypto, KEX, cipher, MAC, and signature providers
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**

# BouncyCastle cryptographic providers
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Moshi JSON adapters & DTO models
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.termiusx.data.repository.Backup* { *; }

# Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
