# AT POS TRADER — Production ProGuard / R8 Keep Rules

# Preserve line numbers and obfuscated source names for Play Console crash diagnostics
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Credential Manager & Google Play Services Auth provider rules
-keep class androidx.credentials.** { *; }
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Firebase Firestore Data Models (reflection-based toObject / @Keep / @IgnoreExtraProperties)
-keep class com.example.data.model.** { *; }
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
}

# Preserve Kotlin Enum serialization / reflection helpers
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Moshi & Retrofit / OkHttp
-keep class com.squareup.moshi.** { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# ML Kit Barcode Scanning & CameraX
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-keep class androidx.camera.** { *; }
-dontwarn com.google.mlkit.**

# ZXing defensive rules (in case transitive/bundled barcode encoders are used)
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Bluetooth ESC/POS thermal printer classes & Socket APIs
-keep class com.example.core.BluetoothPrinterManager { *; }
-keep class com.example.core.BluetoothPrinterManager$** { *; }
-keep class com.example.core.SavedBluetoothPrinter { *; }
-keep class android.bluetooth.** { *; }
