"""USB Cam - Windows receiver. Shows the phone camera in HD over USB.
Keys: R rotate 90 | M mirror | F fullscreen | V virtual webcam (needs OBS installed) | Q quit
"""
import os, socket, struct, subprocess, sys, threading, time
import cv2, numpy as np
try:
    import pyvirtualcam
except Exception:
    pyvirtualcam = None

PORT = 8554
VW, VH = 1920, 1080          # fixed virtual camera size
ADB = "adb"
for c in (os.path.join(os.path.dirname(os.path.abspath(sys.argv[0])), "platform-tools", "adb.exe"),):
    if os.path.exists(c): ADB = c

def setup_adb():
    try:
        subprocess.run([ADB, "start-server"], capture_output=True)
        subprocess.run([ADB, "forward", f"tcp:{PORT}", f"tcp:{PORT}"], capture_output=True, check=True)
    except Exception as e:
        print("adb problem:", e)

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
                img = cv2.imdecode(np.frombuffer(recvn(s, ln), np.uint8), cv2.IMREAD_COLOR)
                if img is not None:
                    state["frame"], state["rot"] = img, rot
        except Exception:
            state["ok"] = False
            time.sleep(1)

ROT = {90: cv2.ROTATE_90_CLOCKWISE, 180: cv2.ROTATE_180, 270: cv2.ROTATE_90_COUNTERCLOCKWISE}

def letterbox(f, w, h):
    """Fit frame inside a fixed w x h black canvas (keeps aspect ratio)."""
    fh, fw = f.shape[:2]
    sc = min(w / fw, h / fh)
    nw, nh = int(fw * sc), int(fh * sc)
    canvas = np.zeros((h, w, 3), np.uint8)
    x, y = (w - nw) // 2, (h - nh) // 2
    canvas[y:y + nh, x:x + nw] = cv2.resize(f, (nw, nh))
    return canvas

def main():
    threading.Thread(target=receiver, daemon=True).start()
    extra, mirror, full, vcam, msg = 0, False, False, None, ""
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
                try:
                    vcam.send(cv2.cvtColor(letterbox(f, VW, VH), cv2.COLOR_BGR2RGB))
                except Exception as e:
                    msg = f"Virtual cam error: {e}"; vcam = None
        show = f.copy()
        if msg:
            cv2.putText(show, msg[:90], (20, 40), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 255), 2)
        cv2.imshow(win, show)
        k = cv2.waitKey(10) & 0xFF
        if k in (ord('q'), 27) or cv2.getWindowProperty(win, cv2.WND_PROP_VISIBLE) < 1: break
        elif k == ord('r'): extra = (extra + 90) % 360
        elif k == ord('m'): mirror = not mirror
        elif k == ord('f'):
            full = not full
            cv2.setWindowProperty(win, cv2.WND_PROP_FULLSCREEN, cv2.WINDOW_FULLSCREEN if full else cv2.WINDOW_NORMAL)
        elif k == ord('v'):
            if vcam:
                vcam.close(); vcam = None; msg = "Virtual camera OFF"
            elif pyvirtualcam is None:
                msg = "pyvirtualcam missing in this build"
            else:
                try:
                    vcam = pyvirtualcam.Camera(width=VW, height=VH, fps=30)
                    msg = "Virtual camera ON: choose '%s' in Zoom/Teams" % vcam.device
                except Exception as e:
                    msg = "Install OBS Studio, start+stop its Virtual Camera once. " + str(e)[:60]
    cv2.destroyAllWindows()

if __name__ == "__main__":
    main()
