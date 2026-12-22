# TermiusX ProGuard / R8 Keep Rules

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# JSch (mwiede fork) loads KEX, ciphers, MACs, signatures, and userauth providers via Class.forName
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn com.jcraft.jzlib.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.naming.**
-dontwarn com.sun.jna.**
-dontwarn org.newsclub.net.unix.**

# BouncyCastle cryptographic providers registered dynamically with java.security.Security
-keep class org.bouncycastle.jce.provider.** { *; }
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.crypto.** { *; }
-keep class org.bouncycastle.asn1.** { *; }
-keep class org.bouncycastle.math.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# Moshi @JsonClass(generateAdapter = true) models & KSP-generated JsonAdapters
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.termiusx.data.local.**JsonAdapter { *; }
-keep class com.termiusx.data.repository.**JsonAdapter { *; }
-keep class com.termiusx.data.repository.VaultBackup* { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# Room database, entities, DAOs & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Enums serialized by name via valueOf(...) in Room / DataStore
-keepclassmembers enum com.termiusx.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Kotlin metadata for reflection / Moshi KotlinJsonAdapterFactory fallback
-keep class kotlin.Metadata { *; }
