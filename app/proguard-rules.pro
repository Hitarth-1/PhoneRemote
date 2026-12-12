# Keep Bluetooth HID callbacks and Android entry points intact
-keepclassmembers class * extends android.bluetooth.BluetoothHidDevice$Callback {
    *;
}
