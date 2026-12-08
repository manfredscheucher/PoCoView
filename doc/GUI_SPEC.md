# GUI spec log

Requests and decisions about the GUI. Newest first.

## 2026-12-08: Example links (web)

Manfred: "wenn example geöffnet wird ... so nen code oben in der url, bzw auch damit man über nen
vorgegebenen code direkt zum beispiel kommt bzw sonst dialog wenn nicht vorhanden ... für alle
einheitlich"; later: "dass eine example datei mehrere beinhalten kann, bzw dass familien auch
konstruiert werden, da machst dann sowas wie example=family&parameter=value ... bzw bei den dateien
mit mehreren examples (fest) sowas wie &number=xy". Same spec in ArrView, RotSysView, ksat-chess.

- Opening an example (Examples > Load, or `<` `>` / PageUp/PageDown in its sets) writes
  `?example=<name>` into the address with `history.replaceState` (no reload, no history entry; path,
  hash and other parameters kept). Several sets add `&number=<k>` (1-based, as "set k/m").
- Link names, one namespace (ExampleLinkTest checks they are unique): a bundled set's `name`
  (`n13-c1-min-convex-3-4-5-holes`); an order type file its file name without extension
  (`otypes07&number=17`); projective classes `projective-classes-n7&number=3` (the name the app
  already shows); a family its id with its parameter `n` as entered (`?example=horton&n=9`, which
  makes 16 points).
- Loading the page with such a link opens it instead of the start set. `number` not a number or out
  of range: member 1 and a note in the toolbar status; a family's `n` likewise (default n = 16);
  missing ones mean member 1 / n = 16 without note. Unknown name: the link is removed and the
  Examples dialog opens with the line "Example not found: <name>" at its top (start set stays).
- Cross-app alignment (2026-12-08, same in ArrView, PoCoView, RotSysView, ksat-chess): notes
  "<name> has no number <k>, showing number 1" and "<id>: no n = <v>, showing n = <default>" in the
  status line; "Example not found: <name>" in the Examples dialog (`examples-notice`), because the
  full-size dialog covers the status line; it goes when the dialog closes.
- The link stays exactly while the shown points are that member as loaded: any change of the points
  (drag, add, delete, Apply, optimizers, Move to infinity) removes it; undo back, or stepping to an
  unedited member, shows it again. Open file, Import, Random remove it. The start set leaves the
  address untouched.
- Code: `ui/ExampleUrl.kt` (parse/format, `PageAddress` seam: `pageQuery`/`replacePageQuery`, JS
  actual, no-op on the desktop), `AppState.openExample`/`openLinkedExample`/`exampleUrl`. Tests:
  `ExampleUrlTest` (common), `ExampleLinkTest` (state + App).

## 2026-12-08: No "Widgets" label in the toolbar

Manfred: the "Widgets" label in front of the widget chips goes, it adds nothing. The chips stay,
separated from "Lock order type" by the divider only.

## 2026-12-07: Cross-app pass, coordinator decisions

- Welcome notice: the extra "Examples" button is gone (convention: one line, Feedback · Source, Don't
  show again); the notice action mechanism with it.
- View menu: widget toggles show their key (1 to 4) right-aligned in the shortcut style, not "(1)".
- Examples: tags as small text right after the name (" · "), the (i) right after them (before: at the
  far right); a family's description is behind its (i), not a line in front.
- A wrapped title (phones) keeps its "check needed" tag and (i) right after its text: `TightText` (in `Info.kt`) is only as wide as its longest line; used in the Examples tree headers and leaves of all five apps.
- Help may use accented letters (Füredi, Palásti); HelpClaimsTest allows letters besides ASCII.
- Review fix: a leaf is one row (no FlowRow); name and tags in `NameAndTags` (Info.kt): both at natural width when they fit, otherwise the tags get at most 40 % and the name the rest; nothing wraps that fits, neither is squeezed into a column.

## 2026-12-07: Final cross-app pass

- Info box: a 1 dp outlineVariant border around the surfaceVariant box (it hardly showed on the
  dialog background, #E6E6E6 on #EDEDED); the same in all five apps.

## 2026-12-07: Cross-app review items finished (UI_CONVENTIONS points 8 and 9)

Checked each item of the 2026-12-06 entry against the code; all were in place except the two below.
- Info text: now in RotSysView's surfaceVariant box (rounded 6 dp, 10/6 dp padding) everywhere
  `InfoText` is used (Examples (i), Help "More info", widget infos). The 2026-12-06 note "no
  surfaceVariant box yet" is done.
- Group titles: the extremal groups were briefly title case (commit 6af0965), then back to the
  approved sentence case (coordinator's decision, as ArrView and RotSysView: "Extremal point sets",
  "Holes and convex gons", ...). "Order Types" / "Projective Classes" stay as the owner wrote them.
- Load/parse errors stay a modal dialog (2026-12-06 decision, confirmed with the reviewer again).
- Entries that open a dialog end in "…" (U+2026), not "...": Examples…, Import…, Random…, Export…,
  Open file…, Save file…, Export SVG…, Export Ipe…, Select properties…, the Help pages, About
  PoCoView… (also in doc/USER_GUIDE.md and in Help). `HelpClaimsTest.plainText` now allows "…" and
  "−" besides ASCII (the menus use both and the web font has them); this replaces the older
  "menu paths in ASCII" rule below.
- "Check needed" tag (`ui/CheckNeeded.kt`, RotSysView's) in the Examples dialog for the open items of
  doc/CHECK_NEEDED.md: `"checkNeeded": true` on the three sets with a source suffix in the name
  (groups and supergroups can carry it too; none does now). Tests: `ExamplesTest.groupsAndCounts`,
  `ExamplesDialogUiTest.openItemsShowTheCheckNeededTag`.
- Group-level (i) (ArrView's, found by the reviewer): the projective classes explanation is behind
  the (i) of the "Projective Classes" node, once, instead of on each of its five entries; the entries
  keep only the source line (the owner's "behind the (i) of a file"). Order Types has no group text.
- Bug found in the browser check: Undo after Move to infinity (or Apply coordinates, a minimize run)
  left an empty canvas, because the view stayed fitted to the transformed set. A step that refitted
  the view now refits again on undo and redo (`UndoStep.refit`; `MoveToInfinityUiTest`).
- Phone width (390 px), coordinator's decisions: a fit keeps at least point radius + 24 px free on
  every side (labels sit above right of their points; 7.5 % of a 200 px canvas was too little and cut
  them; `ViewTransform.margin`, `RefitOnResizeUiTest.aSmallCanvasKeepsRoomForTheLabels`). The set
  navigation "< i / n >" is one unit in the toolbar, so it wraps as a whole
  (`HeaderUiTest.setNavigationStaysOnOneRowOnAPhone`). "Convex position" has no subtitle (it only
  repeated the name; `PointSetFamily.description` is optional).

## 2026-12-07: Examples tree "Database", no source branding as labels (owner's spec)

Spec (literal): the Examples tree is

    Examples -> Database
                  -> Order Types
                  -> Projective Classes

plus the other groups as they were (Families first, Extremal point sets). "Database" is one node with
the two children, title case as written. Guiding principle: the data (what it is, its properties) is
in front; where it comes from is secondary, only behind the (i) / More info of a file or set.
- index.json: the "projective" supergroup is gone; its group is the second group of "Database".
  Database has two groups now, so it is a real node (no longer flattened to "Order types").
- The "Graz order type database" branding is gone from every visible label. The (i) of an order type
  file shows one link line "Source: order type database, TU Graz" (the database URL); the (i) of a
  projective classes entry shows its explanation and the same link line. Supersedes the 2026-12-06
  note that the link is only in Help > Further reading.
- Help > Further reading keeps one plain line "Order type database: all order types of small point
  sets" (without "(Graz)"); the PoSeZo line lost "(EuroGIGA project ComPoSe)".
- Tests: `ExamplesTest.groupsAndCounts`, `ExamplesDialogUiTest` (tree, (i) source, projective
  classes), `HelpClaimsTest.noBranding`, `CrossAppConsistencyUiTest`, `NumberFieldUiTest`.
- Descriptions of same-property siblings unified (claims unchanged): "Without convex 6-gons." (was
  "6-gon."), "Without a 6-crossing family." (was "Does not contain a crossing family of size 6 or more.").
- Open, in doc/CHECK_NEEDED.md (not changed, needs the owner): three set names carry their source as
  a suffix, as doc/DEVELOPMENT.md prescribes for two sets with the same description
  (`...-graz-prague`, `...-brass-moser-pach`, `...-kalbfleisch-stanton`); title case of the other groups.

## 2026-12-06: Cross-app consistency (UI conventions, reference components)

From the cross-app review of PoCoView, ArrView, RotSysView, ksat-chess and ktoy; the binding
conventions are the shared UI_CONVENTIONS (point 8: reference components, decided 2026-12-06).
Tests: `CrossAppConsistencyUiTest` (plus updates in `HeaderUiTest`, `ExamplesDialogUiTest`,
`ExamplesTest`, `NumberFieldUiTest`).
- Welcome notice: as ksat-chess's, the text plus the links "Feedback" (mail) and "Source" (the
  repository), "Feedback welcome · Source". The Examples button stays (it fits; on a phone the
  buttons go below the text). `NoticeBar` is now ksat-chess's/RotSysView's: no line limit at any
  width (text and links are never cut), buttons below the text under 600 dp, drawn close cross.
- Disabled entries say why: "Undo (nothing to undo)", "Redo (nothing to redo)", "Delete selected
  point (none selected)" (shorter than "no point selected", which wrapped in the menu).
- Examples: Families first, so "Convex position" is the first entry. The (i) of an order type file
  no longer says "All 1 order types of 3 points (Graz order type database)" (it repeated the row and
  was bad grammar for n = 3), but only the source: "Found in the order type database of
  O. Aichholzer, F. Aurenhammer and H. Krasser (Help > Further reading)."; the projective classes
  (i) ends with the same sentence. The database link was removed from index.json: it is only in
  Help > Further reading. Descriptions no longer repeat the size that the "n = .." tag shows
  ("Set of 10 points with only one convex 5-hole." -> "With only one convex 5-hole."; bicolored sets
  keep the color split, "32 blue, 32 red, without ..."); only the redundant part was cut, the claims
  are unchanged.
- Info icon: RotSysView's look (18 dp circle in primary, filled while open) with ArrView's 32 dp
  touch target. The open text keeps PoCoView's plain style (no surfaceVariant box yet).
- Number fields and their −/+ buttons: 40 dp high (was 32).
- Drawn glyphs (`Glyphs.kt`): View/Edit menu check marks are ksat-chess's drawn tick (no "✓"; the
  layout items lost their leading spaces, the icon column aligns them); widget headers close with
  the same drawn cross as the notice bar (was the letter "x").
- Load/parse errors ("Cannot open …", "Cannot import the text", "Cannot apply the coordinates",
  save errors) stay a modal dialog: the action the user asked for failed and nothing changed, so it
  needs an acknowledgement; ArrView and RotSysView do the same (decided with the reviewer).
- index.html: `<link rel="icon" href="data:,">`, no favicon request and no 404.
- Not done here (other conventions points, not in this task): "..." vs "…" in menu entries.

## 2026-12-05: Projective classes, Move to infinity, encodings (owner's spec, UX delegated)

UX details were delegated by Manfred and decided with a fresh reviewer; the algorithms are literal
ports of pyotlib2 (`core/Projective.kt`, `core/PointRotation.kt`), checked against reference values
of pyotlib2 itself (`scripts/probe/projective_reference.py`, `ProjectiveClassTest`).

### Progress bar instead of the progress dialog (open point 4d)

Decided with the reviewer: non-modal is safe and better, but edits are not disabled during a run;
the existing semantics stay: every edit (drag, delete, add, undo/redo, load, apply coordinates, a
new operation) cancels the run, and the run's changes are one undo step (pushed at its first
step), so undo after the stop restores the start. Disabling every edit path instead would be a
large, bug-prone sweep (drag, menus, shortcuts, the coordinates editor).
- `ProgressBar` in the bar slot above the canvas, below a notice (it never replaces one): a small
  indeterminate indicator, the operation, "(repeat)", the progress text, Abort. No close, no
  "Don't show again". The canvas stays visible, so a Repeat run can be watched.
- An edit that stops a run leaves the note "<operation>: stopped by an edit" (the edit's own undo
  step does not clear it); Abort still says "aborted". Escape on the canvas (no menu open) aborts
  a run, otherwise it deselects as before. Run and Repeat stay disabled while busy. Selecting a
  point or opening the context menu does not stop the run (a drag starts only on movement).
- M, B and Enter start nothing while a run goes on (before, the modal dialog swallowed them; now
  they would have stopped the run and started another). The note lives until the next message,
  undo/redo, the end of the drag or the edit after the stopping one. The bar takes room above the
  canvas, so the canvas is about 40 dp lower while a run goes on (accepted; an overlay would hide
  the top of the drawing).
- Tests: `ProgressBarUiTest` (bar instead of a dialog, canvas visible, Abort, Escape, a drag during
  a Repeat run stops it with the note and one undo step back to the start, keys during a run).

### Number fields (open points 4a, 4b)

- The decimal parameters get −/+ like every integer field (`DecimalField(step, range)`): alpha
  step 0.05, range 0..100; acceleration 0.1, 0..1 (the search requires it); T0 0.01, 0..100;
  dT 0.001, 0..1 (a cooling factor). Steps rounded to the step's decimals (no float noise),
  clamped to the range; typed values outside the range are not taken (red border). The field is as
  wide as the longest value of the range with these decimals. Steps checked with the reviewer.
- bounddiam documents -1 (start diameter) but the field took digits only: its range is now
  -1..999999 (`SearchParam.intRange`), the field takes a leading minus when its range has negative
  values, and − at 0 reaches -1. Tests: `NumberFieldUiTest`.

### Encodings (Data widget)

- Owner: show (a) the current chirotope, (b) the order type = lex-min over relabelings, (c) the
  projective class = lex-min over the class (pyotlib2 `lexmin`, `lexmin --projective`,
  `enum-projective`). Format: pyotlib2's chirotope text (blt), one `+`/`-` per triple i < j < k in
  lexicographic order (`+` = counter-clockwise); (b) and (c) are the chirotopes of pyotlib2's
  lex-min lambda matrices (`get_lex_min` over natural labelings and mirror images; class
  representer = smallest lex-min matrix of the class).
- Place, decided with the reviewer: a part of the Data widget below the hash, not a fifth widget
  (Data already holds the identity of the order type: hash, lambda matrix; a fifth chip/key would
  add UI). Collapsed by default (Show / Hide), so nothing is computed on every edit; an (i) with one
  line per encoding. A 3-way choice of FilterChips "Chirotope | Order type | Projective class", the
  string in a selectable monospace box (at most 3000 characters shown, scrolling), its length and
  Copy (copies all).
- Computed only while shown, for the chosen encoding, off the UI thread (`produceState` keyed on
  the order type hash and the encoding: a new order type cancels a running computation),
  "computing…" meanwhile. Reasons instead of a string: "needs 3 points", "needs general position";
  the order type up to 300 points (`ORDER_TYPE_MAX_N`: the chirotope reconstruction needs C(n,3)
  bytes), the projective class up to 100 points (`PROJECTIVE_CLASS_MAX_N`); their chips are
  disabled above. "Order type" identifies mirror images too (pyotlib2's `get_lex_min` takes the
  mirror images; the owner wrote "lexmin over all relabelings").
  Measured on the JVM: a class has exactly C(n,2)+1 order types for these random sets, n = 64 takes
  0.19 s, n = 100 1.3 s (the browser is slower, but the computation yields and is canceled by an edit).
- Tests: `ProjectiveClassTest.encodingsMatchPyotlib2` (three sets, pyotlib2 strings and class
  sizes), `differentOrderTypesOfOneClassShareTheEncoding`, `EncodingsUiTest` (collapsed until
  shown, the three strings, Move to infinity keeps (c) and changes (b), the reasons, the limit).

### Projective classes in Examples

- A top-level node "Projective classes" right after "Order types" (a flat supergroup like Order
  types; "most basic first"), leaves "n = 3 (1)" to "n = 7 (11)" in the pattern of the order type
  leaves, chooser "class: − [k] + of 11", (i): one short line on what a class is, that each is shown
  by its lex-min order type with canonical labels, and the database link.
- Precomputed, not computed in the dialog: index.json lists for each order type file the numbers of
  the sets that are the lex-min order types of their classes (`"projectiveClasses": [...]`, in
  pyotlib2's `unify --projective` order). `ProjectiveClassTest` recomputes them with the Kotlin port
  (BFS over extremal point flips) and compares with pyotlib2's output (n = 3..7: 1, 1, 1, 4, 11).
- Load brings all classes of that n as one multi-set file ("set i/n" steps through them), each
  representative relabeled (and mirrored, x and y swapped, if the lex-min form is the mirror image)
  to its lex-min labeling, so chirotope, order type and projective class encodings coincide.
  Reviewer: say so in the (i), so the different labels are not taken for an error.
- Selecting or changing the class number computes nothing (`ExamplesDialogUiTest.
  projectiveClassesComputeNothingUntilLoad`, counter `classSetsBuilt` as `familyGenerations`).

### Examples: browse by property (open point 4c)

Decided with the reviewer: tags only, no filter chips. The ~30 single sets are already grouped by
their property (Holes and convex gons, Crossing number, Bicolored sets, ...); chips such as
"n <= 10" would be arbitrary thresholds and cost room. Each single set shows small tags next to its
name: "n = 22" always, "2 colors" only outside "Bicolored sets" (there it is the group's property).
Within a group the sets are sorted by n. Browse/filter by property is thus met by the property
groups plus the tags; revisit filtering if the number of sets grows a lot (more than about 60).

### Move to infinity (point context menu)

- Offered only for convex hull vertices of a set in general position with at least 3 points.
  Otherwise the entry is shown disabled with the reason, like "Add point here (not in the exit
  edges view)": "(needs 3 points)", "(not in general position)" (wins over the next),
  "(not on the convex hull)".
- The transformation (pyotlib2 `rotate_by_flip` with the flip vector F = e_k):
  1. Center the points and scale them into the unit disk (similarity, det > 0; not in pyotlib2,
     only makes the picture independent of the coordinate size).
  2. Homogeneous vectors w_i = G_i (x_i, y_i, 1), G_k = -1, G_i = +1 otherwise.
  3. A strict separator c with c . w_i > 0 for all i, i.e. a line with k strictly on one side and
     all other points on the other. pyotlib2 takes any feasible point of a linear program (scipy
     HiGHS); here: the max-margin line (perpendicular bisector between k and the nearest point of
     the convex hull of the others), so no point goes needlessly far out. Any strict separator
     gives the same order type.
  4. The chart T = [e1; e2; c/|c|] with det T > 0, c completed to a right-handed orthonormal basis
     exactly as in pyotlib2 (e1 = c x e_m normalized, m = argmin |c_m|; e2 = c x e1). Point i
     becomes ((T w_i)_1 / (T w_i)_3, (T w_i)_2 / (T w_i)_3).
  5. An affine map making the covariance of the points the identity (not in pyotlib2; positive
     determinant, so all orientations stay). Decided after the web check: the chart alone gave
     flat, squashed pictures, which got worse with every further move.
  6. Integer coordinates (pyotlib2 returns floats): scale to |c| <= 2^b and round, b = 10 .. 29,
     the first b whose rounded set has exactly the flipped orientations. If none, the status says
     so and nothing changes (possible when k lies almost on the hull of the others: the double
     chart is then too imprecise; not seen in tests).
- Result: every triple containing k turns the other way, all others stay (lambda matrix equal to
  pyotlib2 `flip_point(k)`); same projective class; colors kept. One undo step; the view refits.
- Tests: `ProjectiveClassTest.moveToInfinityFlipsExactlyTheTriplesOfThePoint` (40 random sets,
  every hull vertex, also moving back), `MoveToInfinityUiTest` (entry, disabled reasons, undo/redo,
  refit).

## 2026-12-05: Owner feedback round (less text, Examples, notices, number fields)

- Selecting a family in Examples was slow (Horton): `HortonFamily.maxN` built every Horton set up
  to the coordinate limit. Now `maxN` is the constant 256 (FamiliesTest checks it is the largest
  that fits) and the sets are built only by `generate`, i.e. on Load. Selecting a family or
  changing its n computes nothing (`ExamplesDialogUiTest.choosingAFamilyComputesNothing`).
- Number inputs (ktoy's StepsPerSecInput + NumberField, Int variant): one component `NumberField`
  for every integer input (Random n and grid, family n, order type number, all optimizer and search
  parameters, Max. widgets): "label:", "−", a 32 dp high bordered field as wide as the longest value
  of its range, "+" (32 dp square). Local edit buffer; only values in the range are taken, the
  border is red otherwise and the dialog action (Generate, Load) is off; −/+ clamp into the range.
  Parameters without a range of their own use 0..999999. Decimal parameters (alpha, acceleration,
  T0, dT) use the same field without −/+ (`DecimalField`).
- UI conventions shared by all of Manfred's apps (coordinator file, 2026-12-05): examples grouped
  by what they are, names and one short line, sources only behind the info element; one info
  element; notices in a bar; ktoy number fields; short texts; mouse and touch.
- Notices: one reusable `NoticeBar` (as ArrView's, same look: tertiary container, one line, an
  optional action button, "Don't show again", a drawn close cross: the web font has no ✕ glyph) between the toolbar and the canvas; it blocks
  nothing. Dialog audit (fresh reviewer): purely informational were the Welcome dialog, "N point sets
  loaded" and "Points cannot be added here"; all three are now notices, with their old pref keys
  (`welcome`, `setsNotice`, `exitEdgesAddNotice`) so a "Don't show again" from before still holds.
  The Welcome notice keeps an "Examples" button. After "Don't show again" of the exit edges notice the
  canvas menu shows "Add point here (not in the exit edges view)" disabled. A load closes a stale
  notice. Kept as dialogs: Save changes? (data loss), Save file (format decision), the tools the user
  opens (Examples, Import, Export, Random, Select properties), Help and About (reading pages), Error
  (a bar would be hidden behind an open Import dialog), and the progress dialog with Abort (not
  informational; whether it should become non-modal was later delegated and decided: the progress bar above).
- Info element: `InfoIcon` (20 dp circled "i") + `InfoText` (the text inline below the item), or
  `MoreInfo` (a "More info" text button) where there is room; never a dialog. The Display widget's
  two (i) (Exit edges only, Snap with grid refinement) and every Examples leaf use it; Help paragraphs
  use "More info".
- Less text: every Help paragraph is one or two short sentences, the theory behind "More info"
  (`HelpPara.more`); HelpClaimsTest checks both parts. Welcome, About and the (i) texts shortened.
  New Help page "Further reading", one line each: order type database, PoSeZo, the exit edges paper
  (https://arxiv.org/abs/1908.05124), pyotlib2.
- Examples: no descriptions on supergroups and groups (removed from index.json and the model); a
  supergroup with one group is shown as that group (so "Database > Order types" is now "Order
  types" on top); the Links node with PoSeZo is gone (Help > Further reading); "Miscellaneous" merged
  into "Universal point sets" (all three are universal sets; groups say what the sets are);
  families in the order Convex position, Horton, Squared Horton; each leaf shows its name and its
  one-line description, with the info element at the right (note, reference, links; families:
  background and references); the feedback box is last. Kept: top-level order Order types,
  Extremal point sets, Families (the index order); nothing called "More examples" exists here.
  Interpretation of "no dialog in between": Examples... opens the tree directly, and the start
  notice's Examples button opens it too, with no dialog before.

## 2026-12-05: Exit edges only

Manfred's request: a display toggle that shows only the exit edges instead of the full drawing of
the edges. Source of truth: the paper "Minimal representations of order types by geometric graphs"
(https://arxiv.org/abs/1908.05124, Definition 2: ab is an exit edge with witness c iff no p makes
the line ap separate b from c or the line bp separate a from c; Corollary 2.4: the exit graph is
supporting) and pyotlib2 `filter_exit_edges`, already ported as `core/ExitEdges.kt`
(`exitEdgeWitnesses`, reused, not reimplemented).
- Name and place: "Exit edges only", a switch in the Display widget below "Line arrangement" with
  an (i) info, and a check item in the View menu. Remembered like the other Display settings, reset
  by "Reset to defaults", off by default.
- Interpretation: "the full drawing of edges" is the line arrangement (the lines through every
  pair). With the switch on (and Line arrangement on) the canvas draws the exit edges as segments
  between their points, in the line color, opacity and width, instead of the lines. Line
  arrangement off still hides all lines (the switch is then disabled in the Display widget). "Lines through it" (hide / normal / highlight for the
  selected point) does not apply to the exit edges. SVG and Ipe exports draw the same.
- Correct and responsive: `AppState.exitEdges` is computed in the background whenever the order
  type changes (drag across a line, undo/redo, edits, optimizer steps) and only while the view is
  on; moves that keep the order type reuse it. After an edit that may renumber points the old edges
  are dropped at once. A computation for an order type that is no longer current is canceled (a
  drag across a line and back, delete and undo in a row: `ExitEdgesStateTest`). Above 60 points the computation starts after 150 ms without further order
  type change (a drag across many lines does not queue computations; the browser computes on its
  UI thread). Measured on the JVM: 200 points, about 0.2 s.
- (The dialog is superseded by a notice in the bar, see the owner feedback round above.)
- No adding in this view (Manfred, via the coordinator): the cells are not visible. "Add point
  here" on empty space opens a dialog ("Points cannot be added here": why, and to turn the view
  off) with OK and "Don't show again", like the Welcome and sets-loaded notices (pref
  `exitEdgesAddNotice` = "off"; the app has no reset for these notices, so none was added). After
  "Don't show again" the entry is shown disabled with "(not in the exit edges view)". The point
  menu is unchanged. Nothing is added either way.
- Help: Widgets page (what exit edges are, the paper link) and the (i) of the switch; user guide
  section "Exit edges". The coordinator's wording "the exit graph is a minimal representation" was
  not used: the paper says exit graphs are supporting but "not always minimal supporting graphs".
  Nor "the witness flips the orientation alone": the paper does not claim that. The texts say what
  Proposition 2.2 gives: the first three points of a continuous motion to become collinear are an
  exit edge and its witness. The two-thirds bound is stated for 4 or more points (3 points have 3
  exit edges).
- Tests: `ExitEdgesTest` (pyotlib2 reference values for five sets, computed with
  `scripts/probe/exit_edges_reference.py`; Definition 2 by brute force on 30 random sets; 200
  points under 3 s, `ExitEdgesSpeedTest`), `ExitEdgesStateTest`, `ExitEdgesViewUiTest` (toggle in the View menu, export, remembered and reset,
  the (i), edges follow a drag across a line, undo and a delete, the dialog, Don't show again, the
  disabled entry, no point added, the point menu, adding again with the view off).

## 2026-12-05: Context menu follow-ups (decided by Claude, delegated by Manfred)

Manfred left these usability decisions to Claude after the tool modes were removed:
- Long press only with a finger or a pen (`PointerType.Touch` / `Stylus`), never with a mouse, also
  on the web. Reason: a mouse has the right-click (and Ctrl+click on a Mac), and with left click =
  select/drag a mouse user often holds the button still on a point before dragging it; a menu
  popping up there would be in the way. A mouse held still and released is a plain click (select or
  deselect), held and then moved it drags. The desktop app keeps no long press at all
  (`MenuGestures.longPress = false`). Pen counts as touch: a pen on a touch screen has no handy
  right-click either. Test: `LongPressUiTest.aMouseHeldStillOpensNoMenuEvenWithTheWebGestures`.
- The canvas context menu closes on an edit that may renumber the points or change their count
  (add, delete, undo, redo, load, apply coordinates), so "Delete" never hits a shifted index. It
  stays open for the steps of a running optimizer or repeated search: those only move
  points and keep their numbers (decision (c) of three; the others were "every new point list
  closes it", which made the menu vanish at once during a run, and "opening the menu stops the
  operation"). Implemented with `AppState.pointsEdits`, a counter bumped in `setPoints`, `undo` and
  `redo` but not by operation steps or drags; the menu remembers the count it was opened at.
  Selecting keeps the menu. In the app this is mostly a safeguard: while an operation runs, its
  modal dialog covers the canvas. Tests: `CanvasMenuClosesOnEditUiTest` (an optimizer step keeps
  the point menu and the "Add point here" menu; these failed before this change).
- "Add point here" takes the position under the menu when the entry is chosen, against the points
  of that moment (they may have moved during a run, and the view may have refitted). This
  supersedes the 2026-12-04 interpretation "the world position is taken when the menu opens".
- Escape closes the canvas context menu (point menu and "Add point here"): the menu takes the focus
  when it opens and closes on Escape, as ArrView's ActionMenu does. Before, Escape did nothing
  there. Test: `CanvasMenuClosesOnEditUiTest.escapeClosesThePointMenuAndTheAddPointMenu`, and
  `MenuLayoutSwitchUiTest` (closes its menus with Escape and with a click outside; after Escape the
  shortcuts work again, the focus is back on the canvas).
- `AppState.addPoint` (nearest grid point, rejected if collinear) is removed; only `addPointAt`
  ("Add point here") remains. Unit tests use `addPointAt` now.
- Crash fix: a window resize that switches the panel layout (portrait, landscape, scrolled columns)
  while the canvas context menu was open threw "RootNodeOwner is already disposed". Ported from
  ArrView (commit e7449e7): the layout switch is applied one recomposition later via
  `PanelArrangement` + `LaunchedEffect`, not in the measure pass, so the menu's popup closes
  cleanly. Test: `MenuLayoutSwitchUiTest` (port of ArrView's, failed before the fix).

## 2026-12-04: No tool modes, "Add point here" in the context menu

Manfred's decisions:
- The tool modes are gone: no `Tool` enum, no "Mode" chips in the toolbar, no V / A / D keys. A
  left click or tap does what Move did: select the point under it, drag it, or deselect on empty
  space. A left click never adds a point.
- Right-click (desktop and web), Ctrl+click on a Mac, long press (web): on a point unchanged ("Point
  i": Select, Delete). On empty space a menu with one item, "Add point here". This supersedes "a long
  press on empty space opens nothing" (2026-11-18) and "Right-click on empty space does nothing"
  (2026-11-17, ktoy look and usability).
- After a long press opened the menu (on a point or on empty space) the release does nothing: no
  tap, no deselect.
- "Add point here" always puts the point into exactly the clicked cell of the line arrangement:
  `snapWithRefinement` whatever the Snap with grid refinement switch says (the switch now only
  affects dropping a dragged point). Coordinates may double; the view zooms out by as much, as for
  a refined drop. No room within ±2^29: the status message, nothing changes. One undo step. The new
  point is selected.
- Kept: Del / Backspace and Edit > Delete selected point.
- Interpretation: the world position of "Add point here" is taken when the menu opens, so zooming
  or panning while the menu is open does not move the target. (Superseded 2026-12-05: it is taken
  when the entry is chosen.)
- Tests: `AddPointHereUiTest` (lands in the clicked cell, same orientation sign as the click with
  every pair, switch off and on, doubling, no room, undo, left click never adds, drag still moves,
  Delete via menu, no tool-mode references left in the sources), `LongPressUiTest` (long press on
  empty space opens the menu, the release adds and deselects nothing), `GridRefineUiTest`,
  `RefitOnResizeUiTest`, `SafeguardUiTest` rewritten without modes.

## 2026-11-30: Parentheses and spelling

Manfred clarified: parentheses are not banned. Subordinate clauses often explain better than many
parentheses, but parentheses are often justified. The plainText test checks only ASCII and "....".
Spelling: American everywhere ("color", "center", "-ize").
Sweep done (Manfred: "amerikanisch passt"): color (also the GUI labels Color, Line color, Their color,
which supersedes "colour stays" below), center, gray, neighbor, canceled, colored, modeled, -ize, in UI,
help, error messages, comments, tests and docs. No persisted name (prefs keys, JSON, Ipe/SVG) was British.

## 2026-11-30: Help restructured like ArrView, plain texts

Request (Manfred, approved from a help review): fix the clear errors; give PoCoView and ArrView the
same help structure: General, the domain pages, Widgets, Formats, Keyboard shortcuts; no parentheses
in help, Welcome and About texts; short and plain.

Decisions:
- Pages: General, Properties, Optimize, Widgets, Formats, Keyboard shortcuts. The Data and Display
  paragraphs moved from General to Widgets, which has one "Name: ..." paragraph per widget; the
  widget is still called Display. The note on sets of a file moved to Formats.
- Formats page: JSON, text with its extensions .txt/.asc/.psz, the color word, the coordinate limit,
  Open file with the order type database files .b08/.b16/.b32 (also .pb08/.pb16/.pb32, n from the
  file name), Import, Save file, Export, Export SVG/Ipe, files with several sets.
- New for first-time users: points numbered from 0 (Point labels), how to color a point (x y R in
  the Data widget; R, B, G drawn red, blue, green), Snap with grid refinement in a short paragraph
  on the Widgets page, off by default and why to use it, not only behind its (i).
- Examples sentence updated: Database with the order types of 3 to 7 points, Extremal point sets,
  Families generated for the chosen n, Links; a selected entry shows its description, then its
  sources.
- Line arrangement defined before "its cell" is used; Lock order type now follows the definition.
- Digits for counts: "at most 2" as in ArrView. Menu paths in ASCII: "View > Select properties...",
  "Help > Formats". American "-ize": Welcome says "visualize". "colour" stays as in the GUI labels.
- Help texts are ASCII only, so the help says "lambda matrix" while the widget title is "λ matrix".
- Later the same day (Manfred): no Greek symbols anywhere in the UI; the widget title is now
  "Lambda matrix".
- About: "PoCoView, the Point Configuration Viewer, is a Kotlin editor and viewer for point sets in
  the plane and their order types. It counts and draws convex hulls, onion layers, crossings,
  k-holes, k-gons and more, and can minimize or beautify coordinates while keeping the order type."
  Triangulations are only counted, so "visualizes" was wrong. The source line is now "The code is
  open source, MIT license: github.com/...", related links "pyotlib2, MIT license: ..." (this
  replaces "(MIT)" from the About layout entry below). The (i) text of Snap with grid refinement
  has no parentheses either.
- Tests: HelpClaimsTest checks ASCII only, no parentheses and no "...." in all help pages, Welcome,
  About and the snap info; every widget has its paragraph; every loadable extension is on the
  Formats page; the numbers and k ranges as before.

## 2026-11-30: About layout, same in all apps

Request (Manfred): a more general description that says it is written in Kotlin; "the code is
open source" with the GitHub link; "Related links"; the feedback box at the very bottom of every
About. Confirmed order: description, "The code is open source (MIT): github.com/...", Related
links (and Literature in ArrView), Terms & privacy (web), Version information, License texts,
feedback box.

## 2026-11-30: Version information collapsed

Request (Manfred, about ktoy, applied to all apps alike): the commit/build line between Terms &
privacy and the license texts looked odd. It is now a TextButton "Version information" / "Hide version
information" in the About dialog, collapsed by default, showing "Commit:", "Committed:" and "Built:"
lines.

## 2026-11-26: Squared Horton sets in Families

Request (Manfred, relayed): add generated families. (1) Squared Horton sets (few k-holes for k = 3..6,
the asymptotically best known construction), exactly as defined in I. Bárány, P. Valtr, "Planar point
sets with a small number of empty convex polygons", Studia Sci. Math. Hungar. 41 (2004) 243-266, and
Valtr's squared Horton set, with n as for Horton. (2) The Goodman-Pollack-Sturmfels construction
(order types that need doubly exponential coordinates), from the paper, only if the source can be read.
Also a list of further family proposals from Manfred's papers (below), not implemented.

Decisions (Squared Horton set, `SquaredHortonFamily` in `core/Families.kt`):
- Definition: Bárány-Valtr, Section 2, "Construction of Λ*", read from the paper (local copy
  BaranyValtr2004_holes.pdf). m = √n − 1 ≥ 1, ε = 1/(10m), random Horton sets H(ε), H'(ε') with
  h_k = (k, ε Σ_{l=1}^{⌊log₂ m⌋} ±(m+1)^{-l}), Λ* = H + T(H'), T(x, y) = (y, x). Valtr's 1992 squared
  Horton set (DCG 7, Section 4: a_ij = h_i + g_j with Horton sets H, G = T(...)) is the same shape with
  fixed Horton sets and ε, ε' given only by conditions; Bárány-Valtr's version is the explicit one, so it
  is the one implemented. Both papers are listed as references.
- Random choices: the paper picks the relative position of H_{i,j} and H_{i+j/2,j} at random. The
  family draws them from its own SplitMix64 generator with seed 2004 + m (not `kotlin.random`, whose
  algorithm may change between Kotlin versions), so the same n always gives the same set, one outcome
  of the random construction. Open question for Manfred: fresh random on every Load instead?
- ε': the paper needs it "sufficiently small" and gives ε' = 1/(20m(m+1)^{1+log₂ m}) as an example. The
  exponent is not an integer unless m is a power of 2, so the family uses ⌈log₂ m⌉, i.e. an ε' at most
  the paper's value (equal for m a power of 2), which keeps the coordinates rational. The test checks
  that this ε' is small enough (Observation 2, below).
- Integer coordinates: everything times 1/ε' (m+1)^{⌊log₂ m⌋}, the same factor on both axes, so the
  set still looks like the square grid.
- n is rounded up to the next square, at least 4 (the paper needs m ≥ 1). n = 4 to 64: for n = 81 the
  coordinates exceed ±2^29. Default n = 16 as for every family.
- Description without √ and ≈ (the web font may lack them; a missing glyph would make Compose fetch a
  fallback font, which the CSP blocks).
- Tests (`FamiliesTest`): size rounding and range; Observation 2 of the paper for every triple of the
  grid, side 2..8 (non-collinear grid triples keep their orientation, triples on a non-vertical grid
  line get the orientation of the corresponding points of H, on a vertical line of T(H')); H and H' are
  Horton by the paper's definition; general position; no 7-hole for n = 16, 36, 64; the hole counts
  satisfy the two f-vector relations the paper uses (Euler, Ahrens et al.; these hold for every set,
  so they check the counter). The paper's counts are asymptotic only (+ o(n²)), so there is no exact
  count to compare for small n; the counts are pinned as regression values (3- to 6-holes): n = 16:
  240, 195, 68, 8; n = 36: 1592, 1562, 669, 104; n = 64: 5560, 5815, 2648, 440 (3-holes 1.36 n², the
  1.62 n² is the limit). A fresh reviewer checked Observation 2 and general position for all sign
  choices for m = 1..7 (Python, exhaustive), so the ε' choice works for every outcome, not just the
  seeded one.
- GUI: `ExamplesDialogUiTest.loadsASquaredHortonSet` (clicks Families, the family, types n = 50, Load:
  64 points); `RenderTest` renders every family. Screenshots checked by hand (probe
  `scripts/probe/SquaredHortonShotProbe.kt`).

Goodman-Pollack-Sturmfels: not implemented. The source (J. E. Goodman, R. Pollack, B. Sturmfels,
"The intrinsic spread of a configuration in R^d", J. Amer. Math. Soc. 3 (1990) 639-651; STOC 1989
"Coordinate representation of order types requires exponential storage") could not be read: no local
copy, ams.org and dl.acm.org refuse automated downloads. Waiting for the PDF from Manfred. Note: the app
has integer coordinates within ±2^29, so a doubly exponential construction can only be shown for very
small n.

Proposals for further families (not implemented, Manfred decides; read the source before building):
- Erdős-Szekeres construction: 2^{k-2} points without a convex k-gon (Erdős, Szekeres 1961). Saturation
  results for it: Damásdi, Dong, Scheucher, Zeng, "Saturation results around the Erdős-Szekeres
  problem", https://arxiv.org/abs/2312.01223
- Sets with small crossing families: Aichholzer, Kynčl, Scheucher, Valtr, Vogtenhuber, "On
  crossing-families in planar point sets", https://arxiv.org/abs/2109.10705
- Grid constructions with many order types: Scheucher, "Many order types on integer grids of polynomial
  size", https://arxiv.org/abs/2007.15334

## 2026-11-26: Sources belong to the sets, shown last

Request (Manfred, relayed, ArrView as the model, "auch bei pocoview bitte"): keep the grouping of the
examples dialog. Sources (links) belong to the individual sets, not to groups or supergroups; several
per set are fine, and a link goes only onto sets it really is a source for. In the details of a
selected set, description and parameters come first and the sources last ("wenn ich zuerst lese wer
es gemacht hat und dann sehe dass mich die eigenschaft nicht interessiert ist gatsch").

Decisions:
- The only group/supergroup link was the order type database link on Database. It moved to the five
  order type files (n = 3..7), which come from that database. Since b08 files are binary, their
  `files` entry in index.json is `{"file": path, "links": [...]}`. All single sets already had their own
  links (PoSeZo entry, arXiv, paper, thesis); nothing else moved.
- The loader rejects `links` on supergroups and groups, and on the index entry of a .json set (its
  links belong in its file). Supergroups and groups show only their description. The URL dedup
  against group/supergroup links (`shownLinks`) is gone; a set shows each URL once.
- Details order: set = description, note, reference, links (the reference counts as source, so it
  stays with the links at the end); order type file = description, order type chooser, link; family =
  description, n, references (description moved above n, as RotSysView).
- The Links node (general links, PoSeZo) stays.
- No "Data:" line as in RotSysView: the `source` field of the set files is not shown (not asked).
- Superseded: "attach a natural website to a supergroup" and "a set shows only the links its group
  and supergroup do not show" (2026-11-24).

## 2026-11-24: Terms & privacy note (web)

Request (Manfred, relayed by turingmachine-ef): every GitHub Pages site gets the approved "Terms &
privacy" text, word for word the "Draft" section of misc/turingmachine/doc/privacy-github-pages.md,
with the "(Compose sites only)" paragraph but without that label. It goes in the About dialog, web
build only, as in ktoy. "Please let me know" points to the feedback e-mail.

Decisions:
- `ui/TermsPrivacy.kt`, the same in ArrView, PoCoView and RotSysView: heading "Terms & privacy",
  then "Privacy" (4 paragraphs) and "Terms" (1 paragraph, the draft's two lines joined, because
  "please let me know" is a link in it). Shown after the project links, before the build line.
- "privacy statement" links to GitHub's privacy statement, as in the draft; "please let me know"
  opens the same mailto as the feedback box.
- The CSP line in index.html stays (see DEVELOPMENT.md, "No third-party requests").
- Later the same day (Manfred): collapsed by default like the license texts, a TextButton
  "Terms & privacy" / "Hide terms & privacy" in place of the heading.

## 2026-11-24: Examples in supergroups and groups

Request (all three apps uniform, ArrView and RotSysView get the same): group the bundled examples
into supergroups with groups. "Database": the order type database n = 3..7; "Extremal point sets":
the former Singletons categories as groups. Attach a natural website to a supergroup.

Decisions:
- index.json: `supergroups` (id, title, description, links, groups), groups (id, title,
  description, links, files), top-level `links`; description and links optional. Replaces the keys
  `categories` and `orderTypes`, which are no longer read (the group fields title and files keep their
  meaning). Schema in DEVELOPMENT.md.
- Tree: Database, Extremal point sets, Families, Links (Database first; Families are generated in
  code, not in index.json, and stay a top-level node). Everything starts collapsed.
- Supergroup header: like the former top-level headers (▸/▾, SemiBold, divider), title only. When
  open, its description and links show below it, then the groups.
- Group header: "Title (count)", count = number of point sets (an order type file counts each order
  type, so "Order types (157)"); its description and links, if any, show when open. Superseded: group
  headers have no count (see below).
- Database has one group "Order types" with the leaves "n = 3 (1)" ... "n = 7 (135)". The order type
  database link moved from Links to the Database supergroup; PoSeZo stays under Links (it also has
  families, not only extremal sets).
- Collapsing a supergroup or group that holds the selection clears the selection (as before).

Aligned with ArrView/RotSysView/PoCoView: the depth-0 headers (supergroups, and Families and Links,
which stay after them) use titleLarge; group headers show the title only, without the count ("Order
types" instead of "Order types (157)"; the leaves keep "n = 5 (3)"); an open group does not repeat
links its supergroup already shows. 16 dp per level and the collapse rules were already the same.
`ExampleGroup.size` is gone (it only served the count); `doc/img/examples.png` re-rendered.

Review fixes, same as ArrView's dialog:
- The arrow is a drawn triangle (Canvas), not the glyphs ▸/▾: the web font lacks them. (The arrow was
  not already the same, as said above.)
- The description and links of an open supergroup or group: one link per line (Column, 2 dp apart,
  4 dp below), so they wrap at phone width.
- The details of a selected leaf are indented depth * 16 + 48 dp (sets and order types 80, families 64).
- A set shows only the links whose URL its group and supergroup do not show already.
- 4 dp (was 8) below the feedback box. `doc/img/examples.png` re-rendered.

## 2026-11-21: Fixes from the manual walkthrough

Problems found while writing the manual; Manfred: "ja bitte".

- Links to the web app use https://scheucher.dev/PoCoView/ (README, manual, deploy notes).
- Examples dialog: collapsing a node that holds the selection clears the selection, so Load is off
  and nothing out of sight can be loaded. Collapsing other nodes keeps it.
- Every property has its own default color: the palette has at least as many colors as there are
  properties and no red, which belongs to the crossing families (red, bold). Onion layers were red
  and get dark green. The color chooser still offers red. The app has no dark theme, so there is
  nothing to check there.
- About uses the Welcome dialog's feedback question ("Interesting point configurations, ideas or
  general feedback?" + mail); the "early development" sentence is gone.
- This log lists the entries newest first, as its header says.
- The two "Minimize" buttons (Minimize, Minimize w.r.t. property) keep their labels for now.
- Desktop save asks "<name> already exists. Replace it?" before it overwrites a file (yes/no; no
  goes back to the chooser). All saves go through it: Save file, Export SVG, Export Ipe (Manfred:
  "jo").
- Menu items that open a dialog end with "..." (ASCII, as in ArrView and RotSysView; was "…"):
  now also Export SVG, Export Ipe, the Help pages and About PoCoView.

## 2026-11-21: Keyboard shortcuts

Request (all apps, ported from RotSysView): standard keyboard shortcuts. PoCoView's line widths stay
unchanged (Manfred: only the point items are relevant here).

- Ctrl/Cmd+O = Point Set > Open file… (with "Save changes?" first if there are unsaved changes),
  Ctrl/Cmd+S = Point Set > Save file… (the format dialog). The same actions as the menu entries.
- Both also work while a text field has focus or a menu is open, so the browser does not open its
  own Open/Save page. With Shift they do nothing.
- The menu entries show their keys on the right: Open file Ctrl+O, Save file Ctrl+S, Undo Ctrl+Z,
  Redo Ctrl+Shift+Z, Delete selected point Del, Fit 0, Zoom in +, Zoom out −. The widget items keep
  their "(1)".."(4)" in the label; check items (Lock order type F, Line arrangement L) show no key.
- Help > Keyboard shortcuts and doc/USER_GUIDE.md list Ctrl+O and Ctrl+S.
- macOS: inside a text field Ctrl+O is the system's "insert line break" (as in every Mac text
  field), so there Cmd+O opens; on the canvas both work.
- Web: Compose prevents the browser default only when no text field has focus, so main.kt adds a
  window keydown listener (bubble phase) that calls preventDefault for Ctrl/Cmd+O/S without Shift.
  (In the capture phase a focused text field dropped Cmd+O/S.) Claude's addition beyond the
  RotSysView port, needed for "the browser must not open its own dialogs".
- Tests: `SafeguardUiTest.ctrlOAndCtrlSWorkOnTheCanvasAndWhileTyping` (menu shows the keys, Ctrl+S
  and Cmd+O on the canvas and in the Data widget's coordinates field). Web, headless Chrome
  (scripts/probe/web_keys.py): Ctrl and Cmd with O and S, on the canvas and in the coordinates
  field: keydown defaultPrevented, Save file dialog opens, the file picker is called (or "Save
  changes?" first with an unapplied edit).

## 2026-11-20: Export shows the drawing

Request: Manfred: "pocoview hat auch export, passt da alles? also nicht nur arrview sondern überall
export sinnvoll" (PoCoView also has export, is everything fine there? make export sensible
everywhere). Interpretation (coordinator, same as in ArrView): the SVG/Ipe picture shows what the
canvas draws for the drawing itself, with the Display settings; no UI chrome. JSON/text exports are
data and stay as they are.

Before: the export used a fixed point radius (6) and fixed structure pens (1.5 / 4), ignored the
line width for structures, drew polygon outlines fully opaque (canvas: 70 %; in Ipe even at the
13 % fill opacity), drew the lines through the selected point even when set to hide, never drew
them highlighted, and crashed on structures with a stale point index (the canvas skips those).

- Point radius = the Display point size; labels sit point size + 2 right/up of the point.
- Structures: pen 1.5 / 3.5 (emphasized) times the line width, polygon outline at 70 %, fill 13 %,
  segments 50 % / 100 % as on the canvas. Ipe: fill and outline are two paths (one opacity each).
- Lines through the selected point: hide = left out of the arrangement, normal = like the others,
  highlight = drawn in the incident color and width (only while the arrangement is shown, as on
  the canvas). Ipe puts them in their own layer "incident".
- Structures with a vertex outside the point list are skipped.
- Sizes: canvas pixels = SVG units on the 1000-wide page; Ipe = half (500 pt box), the mark size is
  set absolutely (radius = 0.6 x size).
- Unchanged (Claude's reading, as the canvas look without the theme): points without a color token
  are black on a white page, not the theme's onSurface.
- Open file (desktop): the "All point sets" filter label is built from the accepted extensions and
  now lists .pb08/.pb16/.pb32 too.
- Tests: `ExportTest` (point size, structure pens and outline opacity, hide/normal/highlight with and
  without arrangement, Ipe mark size and layers, stale indices, export from an `AppState`). Visually
  checked: app screenshot vs the SVG in headless Chrome and the Ipe file via iperender.

Open questions:
- Export the current view (zoom/pan crop of the canvas) instead of the whole set fitted to the page?
  (Now: fitted. Recommendation: keep fitted, a picture of the set should not depend on the window.)
- Should the selected point be marked in the export (selected color, size, ring)? (Now: no.
  Recommendation: no; it is an editing state, but highlighted incident lines already show it.)
- The red rings around collinear points: not exported (a warning, not part of the drawing).
- Point size relative to the picture: the canvas fit leaves 85 % of the canvas, the page 920 of
  1000 units, so on a small canvas the points look larger relative to the set than in the export.
  Scale sizes by page / canvas size? (Now: no, the export does not depend on the window size.)
- Open file (desktop) starts with the JSON-only filter, so .txt/.b08 files are hidden until the user
  picks "All point sets". Start with "All point sets" instead? (Recommendation: yes.)

## 2026-11-20: Refit on resize

Request: refit the point set to the canvas when the canvas size changes (window resize, a widget
opens or closes). Manfred: "sounds reasonable, also for PoCoView". Same semantics as ArrView:
auto-fit while the user has not zoomed or panned.

Before: a size change kept the view's center and scale (only Fit, loading and optimizer results
fitted), so opening a widget cut off points and closing one left the set small.

- Every canvas size change (window, opening/closing a widget, layout switch, dragging a divider)
  refits, unless the user zoomed or panned since the last fit; then the view keeps its center and
  scale as before.
- Zoom or pan = wheel, pinch, two-finger pan, dragging empty space, +/- keys, Zoom in/out in the
  View menu.
- Reset (auto-fit again): every fit, i.e. Fit (menu, Home, 0), loading a file/example/random set,
  Import, Apply in the Data widget, switching sets, optimizer results.
- Editing does not count as zoom or pan: dragging or adding points, deleting, undo/redo, and the zoom
  out of "Snap with grid refinement" (that one only keeps the picture after doubling coordinates).
  Edits never refit by themselves; the next size change fits the edited set.
- Claude's decision: while a point is being dragged a size change keeps the view (no refit), so the
  picture cannot jump under the pointer; there is no refit after the release either (the next size
  change does it).
- Tests: `RefitOnResizeUiTest` (opening and closing all widgets and portrait keep every point inside
  the canvas and give exactly a fresh fit; after a key zoom, a wheel zoom or a pan the view is kept;
  Fit restores auto-fit; a drag and an Add do not count; a resize during a drag keeps the view).

Open questions:
- Should a size change that happened during a drag refit at the release? (Now: no.)
- Should undo/redo of an edit that moved points out of view refit? (Now: no, only size changes.)

## 2026-11-19: Snap with grid refinement

Manfred: points sit on the grid, and a cell of the line arrangement can be visible without containing
a grid point. Add a setting, off by default; when on, a released drag or an Add takes the 4 grid
points around the release position, and if none is possible, blows up the coordinates and tries
again until the point has room. Plus an info text: everything is computed with exact integers.

- Name: "Snap with grid refinement" (Manfred's suggestion "Allow floats & blow up grid" not taken:
  no float is ever stored). A switch in the Display widget under a new heading "Editing", with a
  round (i) that opens a short popover. Remembered like the other Display settings; "Reset to
  defaults" turns it off.
- Off: unchanged.
- On, at the release of a drag (not during it) or an Add at the real position p: the target cell
  is the cell of p in the line arrangement of the other points. A candidate is possible if it is in
  range, no duplicate, and has the same non-zero orientation as p with every pair of other points
  (so it is in no line through two others, and the order type is the one the user aimed at). Where
  p lies exactly on a line, either side is accepted. The 4 corners of the unit square around p are
  tried nearest first (ties: lower-left, lower-right, upper-left, upper-right).
- None possible: all coordinates and p are multiplied by 2 (exactly 2; the optimizers' internal
  blow-ups are not a separate operation), and the 4 corners are tried again; repeat.
- Lock order type (with no collinear points): the target cell is the point's current cell. A
  release outside it changes nothing (the point stays where the locked drag left it).
- The view zooms out by the same factor, so nothing visibly moves; the coordinates grow.
- The drag (or Add) including its refinement is one undo step. Undo does not change the view, so
  after undoing a refinement the picture is half as large per doubling.
- Limits: coordinates stay within ±2^29 (the app computes with exact Long arithmetic, not BigInt).
  If the next doubling would leave that range, or after the crash guard of 64 doublings, nothing
  changes and the status line says "No room for the point within ±2^29".
- p's signs (only the target) are computed in Double; every candidate is checked with exact
  integer orientations.
- Tests: `GridRefineTest` (cell without grid points needs 2 doublings, no doubling when a corner
  fits, nearest corner, Lock, no room, 2000 random sets and releases never hit the cap) and
  `GridRefineUiTest` (real drags and Add with the setting on and off, the view keeps the picture,
  undo, switch, popover, remembered, reset).

## 2026-11-18: Long press opens the context menu

Manfred: "On the phone a long press is like a right-click, so make the browser do that too." A touch
screen has no right-click, so a long press opens the same context menu as a right-click.

- Ported from ktoy (`EditGestures`): `MenuGestures(rightClick, longPress)` per platform with
  `LocalMenuGestures` for tests. Web: right-click and long press. JVM desktop: right-click only
  (like ktoy).
- A one-finger press held still for the long-press timeout (Compose's `longPressTimeoutMillis`)
  on a point opens the "Point i" menu at the press position. Moving more than the touch slop
  before that is a drag (or pan) as before; after the menu opened, moving and releasing do nothing
  (no tap action).
- Interpretation: a long press on empty space opens nothing (like a right-click there); its release
  then acts as a tap as before (Add adds a point, Move deselects).
- Help (General and Shortcuts) and the user guide say "right-click (long press on touch screens)".

## 2026-11-18: Welcome text

Manfred: the Welcome dialog should say briefly what PoCoView is for (you change a point set by
dragging points; the viewer is for exploring and visualizing its properties). After several drafts
(one with a list of properties, dropped) the first line is now: "PoCoView is a viewer for point sets
in the plane. Change a point set by dragging points and explore and visualize its combinatorial
properties." The first paragraph of Help → General starts with the same text, followed by what an
order type is. Feedback box and buttons unchanged.

## 2026-11-18: Order types in the Examples dialog

Manfred: add the order type database for n = 3 to 7 as an Examples group. The group "Order types" has
one entry per n, "n = 7 (135)"; the counts 1, 2, 3, 16, 135 match the files (size / (2n bytes)) and
are tested. The files are copied from data/otypes/ to composeApp/examples/order-types/ (Graz b08) and
embedded at build time by generateExamples (as hex strings, listed under "orderTypes" in index.json),
so there is no loading.

The selected entry shows "order type: − [ 1 ] + of 135" (the compact number field) and the short line
"Order types of 7 points (Graz order type database)". A number that is not in 1..M shows "1 to M" in
red and disables Load. The chosen number is remembered per n like a family's n.

Claude's choice (preferred by Manfred): Load opens the whole file at the chosen order type, so the
toolbar shows "otypes07 · set 17/135" and set navigation (PageUp/PageDown, < >) reaches the others.

## 2026-11-18: Compact number fields

Manfred: integer inputs were huge (Material's text field is at least 280 dp wide and 56 dp high);
make them reasonable everywhere. Every number input (Random n/grid, family n, the Optimize widget's
parameters) is now one shared `NumberField` modeled on ktoy's steps/sec field: "label:" in front, a
low field with a 1 dp gray rounded border, as high as the buttons (40 dp), mono text centered
vertically, as wide as the longest allowed value (digits of the range's maximum, else 9 digits). The
border turns red when the text is not a number or outside the range; the existing error texts stay
below. Typing, validation and ranges are unchanged.

"−"/"+" buttons (step 1, clamped to the range) only on the point counts: Random n (1..200) and a
family's n (1..max n). Not on grid (a size up to 2^29, stepping by 1 is pointless) or the optimizer
parameters (the buttons would double the width of every parameter row).

## 2026-11-17: Header and status in the toolbar

The menu bar shows "PoCoView" in bold on the right (as in the ksat playground), on the web followed by
"Point configuration viewer". The bottom status bar is gone: the file name (with " · set i/n"), n, the
general position warning and the message moved to the right end of the toolbar row, one line with
ellipsis. The status text keeps a minimum width of 280 dp (Claude's decision, shown to Manfred):
with less room left in its row it wraps to a line of its own instead of shrinking to a few letters. The start set is the
example n13-c1-min-convex-3-4-5-holes, so that is the initial file name (was "points").

## 2026-11-17: Triangulations off by default

Triangulations (exponential) is no longer shown by default. Example files may list property ids in
`"properties"` to switch them on when loaded (like ktoy's `# io: yes`); no example uses it yet.

## 2026-11-17: Adopt ktoy's look and usability

Request: "take over the look of ktoy; it looks much better there, maybe also usability", with
attention to help texts and click/feedback mechanisms. ktoy's GUI spec: `../ktoy/doc/spec.md`
§11–§38. Code is copied (ktoy is public, kotlin-common private, so no shared module).

Accepted packages (all four):

**A. Look**
- Color scheme from ktoy (`KtoyColors`/`KtoyTheme` → `PoCoViewTheme`): teal primary, white/gray
  surfaces, no Material pink tint. The canvas palette stays.
- Bundled DejaVu Sans Mono via `ProvideMonoStyle`/`MonoStyle` instead of `FontFamily.Monospace`
  (proportional on the web).
- Gray menu bar strip; one `LinkText` (#1A4FB0, underlined) for all links.
- Examples tree like ktoy (▸/▾, SemiBold headers, larger rows, dividers).
- `BigDialog` (window minus 16 dp) for Examples, Import/Export, Select properties, Help pages;
  short questions stay AlertDialogs.

**B. Menus / layout**
- ktoy `MenuButton`: one shared open-menu state, one click switches menus, clicking the open
  title closes it, Escape closes, bar scrolls sideways on narrow screens. App shortcuts are
  ignored while a menu is open.
- Bar shows the file name (and "set i/n") on the right instead of "PoCoView" on the left.
- Point Set menu starts with Examples…; "Info" becomes "Help". Radio groups in menus get a gray heading.
- Draggable split between canvas and widget columns (ktoy `SplitPane`).
- ktoy `ScrollbarBox` (vertical and horizontal thumbs).
- Examples dialog state (expanded groups, selection, scroll) survives closing.
- Implemented: dividers between all neighbors (canvas and each widget). Default shares: side by
  side canvas 2 : each widget 1, stacked all equal (replaces the fixed 0.45/0.55). If a side by side
  layout is narrower than 320 dp canvas + 260 dp per widget, the canvas keeps 320 dp and the widget
  columns scroll sideways (as before, now with a ScrollbarBox).

**C. Help / feedback**
- Help menu with pages (General, Properties, Optimize, Keyboard shortcuts) in a BigDialog,
  condensed from `USER_GUIDE.md`.
- Load/parse errors in a modal error dialog; the status line stays for info.
- Main Optimize actions are filled buttons, secondary ones outlined.
- About: license texts generated at build time (incl. DejaVu font).
- Implemented: Help menu = the four pages, then About PoCoView (ktoy order); the old shortcuts
  dialog is the Keyboard shortcuts page. Each paragraph starts with bold lead-in words (on the
  shortcuts page the key). The error dialog is titled "Error" and shows one message
  ("Cannot open X: …", "Cannot import the text: …", "Cannot apply the coordinates: …" for the Data
  widget's Apply, "Cannot load the examples: …"); the examples tree still shows the reason inline.
  Optimizer failures, the random set failure and other notes stay in the status line. Only the run
  buttons are filled; Repeat is outlined, the small Reset stays a text button. License texts:
  PoCoView's LICENSE and the DejaVu font license. As in ktoy, the Kotlin/Compose libraries are not
  listed; pyotlib2 (whose code is ported) has the same author and license, so no extra text.

**D. Remember / safeguard**
- Display settings (layout, max widgets, open widgets, point size, line color/alpha, selected-point
  style, shown/drawn properties) are remembered across starts. Tests use in-memory prefs.
- Replace confirmation only when something would really be lost: the points differ from the last
  load/save. Wording like ktoy: one sentence, buttons [Replace]/[Cancel].
- Closing the window with unsaved changes asks Save… / Discard / Cancel.
- Save dialog: one button per format ("Save JSON", "Save text").
- Implemented: prefs as in ktoy (`Prefs.kt`, JVM tests `-Dpocoview.prefs=memory`, plus `removePref`).
  Remembered: layout, max. widgets, open widgets, point size, line color and opacity, selected point
  (size, color, lines through it, their color and width), line arrangement and point labels,
  divider shares (side by side and stacked), and per property shown/drawn and highlight color. Not
  remembered (not in the list): line width, Highlight, Incident only, Lock order type, mode.
  Display settings are written 0.3 s after the last change (one write per slider drag) and on quit.
  A property's switches are stored only when the user changes them, so a property an example switches
  on is not remembered (Triangulations stays off unless the user switched it on). Corrupt or
  out-of-range stored values give the default or are clamped to the slider range. "Reset to defaults"
  forgets the stored values of exactly the settings it resets.
- Implemented: the clean state is all sets of the file at the last load (also Random, Import,
  Examples) or successful Save file; undoing back to it is clean again. SVG/Ipe export and Copy do
  not count as saving. Confirm wording: "Load?" / "Import?" / "Generate?" / "Open?", text
  "<Action> discards your changes to <file name>.", buttons [<Action>] [Cancel].
- Implemented: "Save changes?" (text "<file name> has unsaved changes.") with Save… / Discard /
  Cancel. Save… opens the Save dialog; a successful save quits, a canceled one (or Cancel in the
  Save dialog) cancels the quit. Window close and the macOS Quit/Cmd+Q go through it (ktoy's
  `closeRequests` + quit handler). Web: ktoy has no beforeunload prompt, so none here.
- Implemented: the Save dialog has no file name line (ktoy has none; the name is suggested by the
  file chooser or used for the download).

Decisions on open points:
- Status messages: pure info ("Saved …", "Loaded …") disappears after 3 s; optimizer results stay
  until the next message. The general-position warning is permanent.
- Right-click on the canvas: a context menu at a point (Select, Delete); right-click no longer
  selects/adds like a left click. No tooltips.
- Menu check items: a click on any menu item, check items included, closes the menu (Manfred,
  2026-11-27, for all his apps: "wenn man so drop down menüs hat erwartet man dass das zu geht").
  Before, View check items kept the menu open.
- Implemented: messages are classified where they are set (`showInfo` / `showNote`). Info, in green
  as in ktoy: Loaded, Saved (also SVG/Ipe), Copied. Everything else stays until the next message
  (optimizer results, aborted, failures, the "not in general position, fix that first" refusal, the
  collinear-point warning). The permanent general-position warning is the "NOT in general position"
  part of the status line, which follows the points. An edit still clears the message.
- Implemented: Delete in the context menu is one undo step like any delete. Right-click on empty
  space does nothing (no pan, no add).

Review fixes (decided with reviewer, following ktoy):
- 12: one "Save changes?" dialog before Load/Examples/Import/Random/Open file and window close/Cmd+Q:
  "Save JSON", "Save text", Discard, Cancel; a save goes on with the action, a failed or canceled
  save cancels it. Replaces the [Replace]/[Cancel] confirm and the two-step close.
- 13: an unapplied coordinates edit in the Data widget counts as an unsaved change (saving the
  points does not apply it, so the dialog stays until Discard or Cancel).
- 14: the menu stays "Point Set"; only this spec's wording was fixed.
- 15: Help pages are plain paragraphs without bold lead-ins; only the keys on the shortcuts page are bold.
- 16: line width is remembered like the other Display settings.
- 17: "Reset to defaults" also resets the divider positions (and forgets them); property switches and
  colors stay.
- 18: "set i/n" stays in the menu bar and the toolbar.
- Second review: a Data widget draft is never saved implicitly; "Save changes?" shows the format
  buttons only when the points are unsaved (draft alone: Discard / Cancel). Switching sets with a
  draft (PageUp/PageDown, < >) asks the same instead of dropping it.

Other review fixes: a file that cannot be read or written shows the error dialog instead of crashing
(a failed save counts as not saved and does not quit); a canvas click that closes a menu does nothing
else; Escape closes a menu also after a View check item; the point context menu is headed "Point i";
Ctrl+click is a right-click on macOS; a layout switch keeps the zoom. On the web, Compose already
suppresses the browser's context menu.

Not taken over: simulator-specific parts (Step/Run bar, PC highlights, per-layer menus), Android-only
parts (PoCoView has jvm + js), ktoy's portrait window size, File → Empty.

## 2026-11-17: Optimize widget simplification (decided, not implemented yet)

Manfred: far too many options and settings. The widget offers only Minimize or Beautify, and
"Keep order type" or "Keep property". If the search finds a configuration that improves the
property, a dialog asks whether to take it. Claude first proposes the exact new UI and checks it
with a reviewer, then implements it.

Minimize, two approaches (Manfred):
1. Minimize the diameter as an integer: going from x to x-1 is a success. The set is squeezed and
   points wander.
2. Minimize the number of bits: success only when the diameter drops below the next power of two,
   i.e. fewer bits are needed. The whole range 0..2^k-1 is used (the set may even be stretched if
   there is room), and the task is to make all LSBs even (or all odd) so that one bit can be
   removed for all coordinates together.

Feedback boxes in ktoy, ksat-chess and the ksat playground: use a question like PoCoView's
("Ideas or general feedback?" + mail) instead of "... is in early development".

## 2026-11-17: Examples without loading

The Examples dialog shows the sets at once (no "Loading…"): the example files are embedded into the
code at build time (`composeApp/examples/`, `generateExamples`) instead of being read as resources.
