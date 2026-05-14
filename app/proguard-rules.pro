# Keep the Shizuku user-service class name stable and preserve its constructors.
-keep class com.willb.batteryhealth.shizuku.PrivilegedBatteryUserService {
    public <init>();
    public <init>(android.content.Context);
    public void destroy();
    public android.os.Bundle readBatteryDetails();
}

# Keep the generated AIDL interface used by the Shizuku worker.
-keep class com.willb.batteryhealth.shizuku.IPrivilegedBatteryService { *; }
-keep class com.willb.batteryhealth.shizuku.IPrivilegedBatteryService$Stub { *; }

# Keep annotations used to preserve the Context constructor.
-keepattributes *Annotation*
