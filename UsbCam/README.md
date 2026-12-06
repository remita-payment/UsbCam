# USB Cam - phone as HD webcam over USB

## Android app (android/)
1. Open the `android` folder in Android Studio, let Gradle sync.
2. Plug in phone (USB debugging ON), press Run. Or Build > Build APK.
3. Open the app and allow camera. Use "1080p/720p" and "Flip camera" buttons.

## Windows app (windows/)
1. Install Python 3.10+ and Android platform-tools (adb) - add adb to PATH.
2. Double-click `run.bat` (or `build_exe.bat` to make UsbCam.exe).
3. Open the phone app first, then start the PC app. Video appears automatically.

Keys: R rotate | M mirror | F fullscreen | V virtual webcam (install OBS Studio for Zoom/Teams use) | Q quit
Portrait/landscape follows how you hold the phone.

## Get the .exe and .apk with no installs (GitHub Actions)
1. Create a free GitHub account and a new repository.
2. Upload the contents of this folder (including the hidden `.github` folder) to it.
3. Open the Actions tab > "Build apps" > Run workflow.
4. After ~5 minutes download `UsbCam-Android-APK` (app-debug.apk) and `UsbCam-Windows` (UsbCam.exe + adb).
