pip install -r requirements.txt pyinstaller
pyinstaller --onefile --name UsbCam usbcam_pc.py
echo Done: dist\UsbCam.exe  (put adb.exe in a platform-tools folder next to it, or have adb in PATH)
