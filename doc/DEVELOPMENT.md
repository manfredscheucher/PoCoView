# Development

## Run and test

```
./scripts/runWeb.sh       # browser with hot reload, http://localhost:8607/
./scripts/runJVM.sh       # desktop app
./scripts/test.sh         # unit tests (JVM)
./scripts/buildWeb.sh     # static site in composeApp/build/dist/js/productionExecutable/
```

`runWeb.sh` opens Chrome; `NO_CHROME=1 ./scripts/runWeb.sh` only starts the server. The port 8607
is set in `composeApp/webpack.config.d/watch.js` and in the `PORT=` line of `runWeb.sh`. Change both
if needed.

## Project layout

Everything is in the single module `composeApp`, package `org.bytefred.pocoview`:

- `core/`: geometry, order type properties, file formats, optimizers. No UI code, unit tested in
  `commonTest`.
- `ui/`: Compose UI (app state, canvas, panels, menus, SVG export). Platform entry points are in
  `jsMain` and `jvmMain`.

The coordinate optimizers (`core/CoordOptimizers.kt`, minimize and beautify) and the exit edges are
literal ports of pyotlib2, which in turn took them from the old pyotlib. The qtvis minimizer
(`core/CellHopping.kt`) is a literal port of the qtvis "try to minimize". Keep them literal: when
something looks odd, check the original first.

Fix that mirrors pyotlib2 (2026-12-05): `minimizeCoords` (even + halve) looped forever when every
point moved to even coordinates but halving did not lower the bits (the convex 4-gon reaches the
unit square). pyotlib2 had the same loop; it now counts such a pass as a trial (pyotlib2 commit
3af7833, kept by 4434192), and `runMinimize` does the same. Test: `MinimizeTerminationTest`.

## Example point sets

Source files in `composeApp/examples/`: one JSON file per set in a subfolder per group
(`singletons/holes/`, `singletons/crossing-families/`, …), the order type database as b08 files
(`order-types/`). `index.json` lists them as a two-level tree, supergroups and groups, in display order:

```json
{
  "supergroups": [
    {
      "id": "database",
      "title": "Database",
      "groups": [
        {"id": "order-types", "title": "Order Types", "files": ["order-types/otypes03.b08", "..."]},
        {"id": "projective-classes", "title": "Projective Classes", "files": [
          {"file": "order-types/otypes07.b08", "projectiveClasses": [1, 2, 3, 4, 6, 7, 8, 9, 12, 16, 32]},
          "..."
        ]}
      ]
    }
  ]
}
```

`id`, `title` and `groups`/`files` are required. Supergroups and groups are named only: the loader
rejects `links` and `description` there and at the top level (general links are in Help > Further
reading). A set file has its own `links`; an order type file is binary, so its entry in `files` may be
`{"file": path, "links": [...]}`, but the bundled ones are plain paths: their source ("Source: order
type database, TU Graz", `ORDER_TYPES_SOURCE` in `ExamplesDialog.kt`) is added behind their (i) by the
dialog. A supergroup with a single group is shown flattened (the group directly).
Supergroup ids are unique, group ids unique within their
supergroup; they make the dialog's tree keys (`SG/<id>`, `G/<supergroup id>/<id>`). In a group's
`files`, `.json` files are single sets, all others are order type files (read with the file formats
of Open file). The sister apps ArrView and
RotSysView use the same tree (supergroup, group).

The `generateExamples` Gradle task embeds `index.json` and every listed file into the generated
`GeneratedExamples.kt`, so the app has them at once (no resource reads); `core/Examples.kt` parses
them at first use. Generated families (Horton sets, squared Horton sets, convex position) are code
in `core/Families.kt` (`PointSetFamily`).

File = the app's JSON point format plus metadata:

```json
{
  "name": "n13-c1-min-convex-3-4-5-holes",
  "n": 13,
  "colors": 1,
  "group": "Holes and Convex Gons",
  "description": "Minimizing the numbers of convex 3-, 4-, and 5-holes.",
  "reference": "original source (paper, or PoSeZo if unpublished)",
  "links": [{"title": "PoSeZo entry", "url": "https://..."}],
  "source": "where the coordinates were taken from",
  "claim": "optional: what the source states",
  "note": "optional remark",
  "properties": ["triangulations"],
  "checkNeeded": true,
  "points": [[x, y], [x, y, "color"]]
}
```

Names: `n<N>-c<colors>-<description>`, lowercase words joined by `-`, numbers without leading
zeros; two sets with the same description get their source as a suffix
(`n16-c1-no-convex-6-gon-kalbfleisch-stanton`). The loader checks the name and `n` (`ExamplesTest`
runs it over all sets). To add a set, add its file under `composeApp/examples/` and list it in
`index.json`; the next build embeds it.

`properties` (optional) lists property ids that are switched on when the example is loaded, for
properties that are off by default but essential for that set (e.g. `triangulations`, which is
exponential and therefore off by default). Unknown ids are rejected by the loader. Loading an example
only switches properties on, never off.

`checkNeeded` (optional, also on supergroups and groups in `index.json`): content not yet approved by
the owner; the Examples dialog shows the amber "check needed" tag (`ui/CheckNeeded.kt`) after its
name or title. Every marked item has a line in doc/CHECK_NEEDED.md; on approval both go.

## Deploy to GitHub Pages

```
./scripts/deployPages.sh
git push origin gh-pages
```

`deployPages.sh` builds the site, copies it into a worktree of the `gh-pages` branch (`.gh-pages/`,
created on first use) and commits it there. It does not push. The site is served from
https://scheucher.dev/PoCoView/ (one-time setup on github.com: Settings, Pages, deploy
from branch `gh-pages`, root).

### No third-party requests

The site must not load anything from other origins (Manfred, 2026-11-24). Compose web fetches
fallback fonts from fonts.gstatic.com for characters no bundled font covers (emoji, CJK, Hebrew,
...), e.g. when such text is typed or pasted; the app's own texts never trigger it. The fallback
downloader is internal to Compose, so `index.html` sets
`<meta http-equiv="Content-Security-Policy" content="connect-src 'self'">` (same line in ArrView,
PoCoView and RotSysView). Such characters then show as boxes, and the console logs
"Failed to download fallback font" with retries. Check after a deploy: type an emoji into a text
field; `performance.getEntriesByType('resource')` must list only same-origin URLs.
