"""Does pyotlib2's minimize_coords terminate on the convex 4-point set? (PoCoView's port loops there.)

Usage (from ~/github/pyotlib2): PYTHONPATH=. timeout 30 .venv/bin/python <PoCoView>/scripts/probe/minimize_loop_original.py
Prints a heartbeat of the main loop via a trace of the halving step.
"""
import sys, time
from pyotlib2.cli.commands import minimize_coords
from pyotlib2.core.small_lambda import SmallLambda

pts = [(0, 0), (100000, 0), (0, 100000), (60000, 70000)]
sl = SmallLambda(len(pts), None, realization=pts)
sl.get_l()
start = time.time()
halvings = [0]
orig_normalize = sys.modules["pyotlib2.cli.commands"]._pts_normalize


def traced(p):
    halvings[0] += 1
    if halvings[0] % 200000 == 0:
        print(f"[{time.time() - start:.1f} s] {halvings[0]} normalize calls, pts={p}", flush=True)
    return orig_normalize(p)


sys.modules["pyotlib2.cli.commands"]._pts_normalize = traced
res = minimize_coords(sl)
print("terminated after", f"{time.time() - start:.2f} s:", res.realization)
