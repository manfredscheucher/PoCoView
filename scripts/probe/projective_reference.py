"""Reference values from pyotlib2 for projective classes and encodings (ProjectiveClassTest, EncodingsTest).

Usage (from ~/github/pyotlib2): PYTHONPATH=. .venv/bin/python <PoCoView>/scripts/probe/projective_reference.py <PoCoView>
"""
import sys
from itertools import combinations
from pathlib import Path

from pyotlib2.algorithms.projective_class import ProjectiveClass
from pyotlib2.cli.commands import unify_pc
from pyotlib2.io.readers import read_order_types
from pyotlib2.core.small_lambda import SmallLambda

root = Path(sys.argv[1])


def blt(sl):
    """The chirotope string (pyotlib2 blt): one +/- per triple a<b<c."""
    o = sl.to_big_lambda().o
    return "".join("+" if o[a, b, c] == 1 else "-" for a, b, c in combinations(range(sl.n), 3))


def compact(sl):
    return ",".join(" ".join(str(int(v)) for v in row) for row in sl.get_l())


for n in range(3, 8):
    ots = list(read_order_types(str(root / f"composeApp/examples/order-types/otypes{n:02d}.b08"), n=n))
    lexmins = [ot.get_lex_min().to_string() for ot in ots]
    reps = list(unify_pc(ots))
    idx = [lexmins.index(r.to_string()) for r in reps]
    print(f"n={n} classes={len(reps)} representativeIndices={idx}")
    for r in reps:
        print("  rep", compact(r))

SETS = {
    "seven": [(0, 0), (13, 2), (21, 11), (15, 20), (4, 17), (8, 9), (12, 7)],
    "triangleTwoInside": [(0, 0), (20, 0), (8, 18), (7, 5), (11, 8)],
    "horton8": [(0, 0), (1, 1), (2, 10), (3, 11), (4, 3), (5, 4), (6, 13), (7, 14)],
}
for name, pts in SETS.items():
    sl = SmallLambda(len(pts), None, realization=pts)
    pc = ProjectiveClass(sl)
    print(name)
    print("  current ", blt(sl))
    print("  ordertype", blt(sl.get_lex_min()))
    print("  projective", blt(pc.representer), "classSize", pc.size())
