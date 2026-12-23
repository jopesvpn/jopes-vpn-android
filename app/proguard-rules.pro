-dontwarn com.google.errorprone.annotations.**
-keep class libv2ray.** { *; }
-keep class go.** { *; }
-keep class com.jopesvpn.vpn.HevTunnel { *; }
-keepattributes *Annotation*, InnerClasses, Signature
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class com.jopesvpn.*** { *; }
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
