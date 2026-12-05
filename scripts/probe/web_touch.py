"""web_cdp.py plus touch and mouse-hold steps (exit edges view check, 2026-12-05):
{"touchhold": [x, y, ms]} (one finger held still), {"touchdrag": [x0, y0, x1, y1]},
{"mousehold": [x, y, ms]} (left button held still, then released), {"rclick": [x, y]}.
Usage: python3 web_touch.py <debug-port> <out-dir> <steps.json>"""
import json, os, sys, time

src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "web_cdp.py")).read().rsplit("\nmain()", 1)[0]
ns = {"__name__": "web_cdp"}
exec(compile(src, "web_cdp.py", "exec"), ns)
Cdp, base64 = ns["Cdp"], ns["base64"]


def touch(c, kind, pts):
    c.call("Input.dispatchTouchEvent", type=kind, touchPoints=[{"x": x, "y": y} for x, y in pts])


def main():
    port, out, steps = sys.argv[1], sys.argv[2], json.load(open(sys.argv[3]))
    c = Cdp(port)
    c.call("Runtime.enable")
    c.call("Page.enable")
    c.call("Emulation.setTouchEmulationEnabled", enabled=True, maxTouchPoints=5)
    for st in steps:
        if "wait" in st:
            c.pump(st["wait"])
        elif "shot" in st:
            r = c.call("Page.captureScreenshot", format="png")
            open(os.path.join(out, st["shot"] + ".png"), "wb").write(base64.b64decode(r["data"]))
        elif "touchhold" in st:
            x, y, ms = st["touchhold"]
            touch(c, "touchStart", [(x, y)])
            c.pump(ms / 1000)
            touch(c, "touchEnd", [])
            c.pump(0.4)
        elif "touchdrag" in st:
            x0, y0, x1, y1 = st["touchdrag"]
            touch(c, "touchStart", [(x0, y0)])
            for t in range(1, 11):
                touch(c, "touchMove", [(x0 + (x1 - x0) * t / 10, y0 + (y1 - y0) * t / 10)])
                c.pump(0.03)
            touch(c, "touchEnd", [])
            c.pump(0.5)
        elif "mousehold" in st:
            x, y, ms = st["mousehold"]
            c.call("Input.dispatchMouseEvent", type="mouseMoved", x=x, y=y)
            c.call("Input.dispatchMouseEvent", type="mousePressed", x=x, y=y, button="left", buttons=1, clickCount=1)
            c.pump(ms / 1000)
            c.call("Input.dispatchMouseEvent", type="mouseReleased", x=x, y=y, button="left", buttons=0, clickCount=1)
            c.pump(0.4)
        elif "click" in st or "rclick" in st:
            x, y = st.get("click") or st["rclick"]
            btn = "right" if "rclick" in st else "left"
            c.call("Input.dispatchMouseEvent", type="mouseMoved", x=x, y=y)
            c.call("Input.dispatchMouseEvent", type="mousePressed", x=x, y=y, button=btn, buttons=2 if btn == "right" else 1, clickCount=1)
            c.call("Input.dispatchMouseEvent", type="mouseReleased", x=x, y=y, button=btn, buttons=0, clickCount=1)
            c.pump(0.4)
        elif "key" in st:
            k = st["key"]
            for t in ("rawKeyDown", "keyUp"):
                c.call("Input.dispatchKeyEvent", type=t, key=k, code=k, windowsVirtualKeyCode={"Escape": 27}.get(k, 0))
            c.pump(0.4)
        elif "eval" in st:
            r = c.call("Runtime.evaluate", expression=st["eval"], returnByValue=True, awaitPromise=True)
            print("eval:", st["eval"][:60], "->", json.dumps(r.get("result", r).get("value", r))[:300])
        elif "reload" in st:
            c.call("Page.reload")
            c.pump(st["reload"] if isinstance(st["reload"], (int, float)) and st["reload"] is not True else 3)
    print("\n".join(c.log) if c.log else "(no console output)")


main()
