# Phone Remote

Minimal monochrome (Nothing-inspired black & white) Android Bluetooth HID remote app for controlling a laptop or PC as a mouse, keyboard, media controller, and presenter — with no extra PC software required.

## Run
1. Open this folder in Android Studio and let Gradle sync.
2. Run on a real Android 9+ phone (emulators do not support `BluetoothHidDevice`).

## Pair & Connect
1. Open Phone Remote and allow Nearby devices permissions so the Bluetooth HID profile registers.
2. Either:
   - Tap **Scan Nearby** in the app and tap **Pair** on your PC, or
   - Tap **Make Discoverable** and add the phone from your PC's Bluetooth settings.
3. If the phone and PC were already paired before installing/opening Phone Remote, unpair/forget the device on **both** the phone and PC, then pair again while Phone Remote is open so the PC discovers the HID service.
4. Once paired, the app keeps the connection alive via a foreground service (`HidService`) and can auto-connect to your favourite or last-used PC.

## 📱 Download PhoneRemote

**Latest Version: v1.0.0**

[⬇️ Download PhoneRemote APK](https://github.com/Hitarth-1/PhoneRemote/raw/refs/heads/main/PhoneRemote-v1.0.apk)

### Installation
1. Download the APK.
2. Open the downloaded file on your Android device.
3. Allow installation from this source if Android asks.
4. Install and enjoy PhoneRemote!