"""web_touch.py at a phone viewport: same steps, but the page is emulated at <width>x<height> (mobile).
Usage: python3 web_phone.py <debug-port> <out-dir> <steps.json> [width] [height]"""
import os, sys

src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "web_touch.py")).read().rsplit("\nmain()", 1)[0]
ns = {"__name__": "web_touch", "__file__": os.path.join(os.path.dirname(os.path.abspath(__file__)), "web_touch.py")}
exec(compile(src, "web_touch.py", "exec"), ns)
w, h = (int(sys.argv[4]), int(sys.argv[5])) if len(sys.argv) > 5 else (390, 844)
Cdp = ns["Cdp"]


class PhoneCdp(Cdp):
    def __init__(self, port):
        super().__init__(port)
        self.call("Emulation.setDeviceMetricsOverride", width=w, height=h, deviceScaleFactor=1, mobile=True)


ns["Cdp"] = PhoneCdp
ns["main"]()
