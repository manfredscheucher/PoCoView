"""Reference exit edges from pyotlib2 for a few point sets (for ExitEdgesTest).

Usage (from ~/github/pyotlib2): PYTHONPATH=. .venv/bin/python <PoCoView>/scripts/probe/exit_edges_reference.py
"""
from pyotlib2.algorithms.exit_edges import filter_exit_edges
from pyotlib2.core.small_lambda import SmallLambda

SETS = {
    "convex5": [(0, 0), (4, 0), (6, 3), (2, 6), (-2, 3)],
    "quadPlusInterior": [(0, 0), (10, 0), (10, 10), (0, 10), (3, 4)],
    "triangleTwoInside": [(0, 0), (20, 0), (8, 18), (7, 5), (11, 8)],
    "seven": [(0, 0), (13, 2), (21, 11), (15, 20), (4, 17), (8, 9), (12, 7)],
    "horton8": [(0, 0), (1, 1), (2, 10), (3, 11), (4, 3), (5, 4), (6, 13), (7, 14)],
}

for name, pts in SETS.items():
    sl = SmallLambda(len(pts), None, realization=pts)
    edges, wit = filter_exit_edges(sl, return_witnesses=True)
    print(name, sorted(edges), {e: sorted(w) for e, w in sorted(wit.items())})
