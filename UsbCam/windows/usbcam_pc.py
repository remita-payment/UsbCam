"""USB Cam - Windows receiver. Shows the phone camera in HD over USB.
Keys: R rotate 90 | M mirror | F fullscreen | V virtual webcam (needs OBS) | Q quit
"""
import os, socket, struct, subprocess, sys, threading, time
import cv2, numpy as np

PORT = 8554
ADB = "adb"
for c in (os.path.join(os.path.dirname(os.path.abspath(sys.argv[0])), "platform-tools", "adb.exe"),):
    if os.path.exists(c): ADB = c

def setup_adb():
    try:
        subprocess.run([ADB, "start-server"], capture_output=True)
        subprocess.run([ADB, "forward", f"tcp:{PORT}", f"tcp:{PORT}"], capture_output=True, check=True)
        return True
    except Exception as e:
        print("adb problem:", e); return False

def recvn(s, n):
    buf = bytearray()
    while len(buf) < n:
        chunk = s.recv(n - len(buf))
        if not chunk: raise ConnectionError
        buf += chunk
    return bytes(buf)

state = {"frame": None, "rot": 0, "ok": False}

def receiver():
    while True:
        try:
            setup_adb()
            s = socket.create_connection(("127.0.0.1", PORT), timeout=3)
            s.settimeout(5)
            state["ok"] = True
            while True:
                rot, ln = struct.unpack(">ii", recvn(s, 8))
                jpg = recvn(s, ln)
                img = cv2.imdecode(np.frombuffer(jpg, np.uint8), cv2.IMREAD_COLOR)
                if img is not None:
                    state["frame"], state["rot"] = img, rot
        except Exception:
            state["ok"] = False
            time.sleep(1)

ROT = {90: cv2.ROTATE_90_CLOCKWISE, 180: cv2.ROTATE_180, 270: cv2.ROTATE_90_COUNTERCLOCKWISE}

def main():
    threading.Thread(target=receiver, daemon=True).start()
    extra, mirror, full, vcam = 0, False, False, None
    win = "USB Cam"
    cv2.namedWindow(win, cv2.WINDOW_NORMAL)
    cv2.resizeWindow(win, 1280, 720)
    while True:
        f = state["frame"]
        if f is None or not state["ok"]:
            f = np.zeros((720, 1280, 3), np.uint8)
            cv2.putText(f, "Connect phone via USB, enable USB debugging, open USB Cam app",
                        (40, 360), cv2.FONT_HERSHEY_SIMPLEX, 0.9, (255, 255, 255), 2)
        else:
            r = (state["rot"] + extra) % 360
            if r in ROT: f = cv2.rotate(f, ROT[r])
            if mirror: f = cv2.flip(f, 1)
            if vcam is not None:
                vcam.send(cv2.cvtColor(f, cv2.COLOR_BGR2RGB))
        cv2.imshow(win, f)
        k = cv2.waitKey(10) & 0xFF
        if k in (ord('q'), 27) or cv2.getWindowProperty(win, cv2.WND_PROP_VISIBLE) < 1: break
        elif k == ord('r'): extra = (extra + 90) % 360
        elif k == ord('m'): mirror = not mirror
        elif k == ord('f'):
            full = not full
            cv2.setWindowProperty(win, cv2.WND_PROP_FULLSCREEN, cv2.WINDOW_FULLSCREEN if full else cv2.WINDOW_NORMAL)
        elif k == ord('v'):
            if vcam: vcam.close(); vcam = None
            elif state["frame"] is not None:
                try:
                    import pyvirtualcam
                    h, w = f.shape[:2]
                    vcam = pyvirtualcam.Camera(width=w, height=h, fps=30)
                    print("Virtual camera:", vcam.device)
                except Exception as e:
                    print("Virtual camera unavailable (install OBS + pyvirtualcam):", e)
    cv2.destroyAllWindows()

if __name__ == "__main__":
    main()
