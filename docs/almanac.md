# The Captain's Almanac: chapter format

The Almanac's content is a datapack (design.md §3.4, ALM2). Each chapter is one JSON file; the text is lang keys, so
the server sends only keys and every client shows its own language. The code lives in
`common/.../almanac/data` (model, loader) and `common/.../almanac/sync` (payloads, client copy).

## Files and ids

- Path: `data/<namespace>/almanac/chapters/<path>.json` (subfolders allowed). The chapter id is `<namespace>:<path>`.
- Any datapack can add chapters in its own namespace, or replace one of ours by shipping the same path (the whole file
  is replaced, the top pack wins).
- The mod's own chapters are generated from `docs/almanac/` (see "The chapter source" below); never hand-edit the
  generated files.
- A broken file (bad JSON, unknown element type, unknown item, coordinates outside the page, no pages) is logged with
  its id and reason and skipped. It never fails the reload and never affects other chapters.
- The server's book is sent to each player on login and to every player after `/reload`; a client that got nothing has
  an empty book.

## Chapter

| Field | Type | Default | Meaning |
|---|---|---|---|
| `title` | lang key | required | Chapter title, also the bookmark's tooltip |
| `order` | int | `1000` | Position in the book; chapters sort by `order`, then by id |
| `bookmark_color` | `"#rrggbb"` | `"#8b1a1a"` | Colour of the chapter's bookmark ribbon |
| `icon` | item id | required | Item drawn on the bookmark; must be a registered item |
| `pages` | list of pages | required | 1 to 256 pages, each `{"elements": [...]}` with up to 64 elements |

Pages are explicit: there is no page-break element. The screen (ALM3) may still continue a page that does not fit.

## Page elements

Every element has a `"type"`. Page coordinates are a unit square per page: `x`/`y` 0 is the top left corner, 1 the
bottom right, so the screen can scale a page to any size. Text, headings, lists and "Show me" buttons flow from the top
in list order; illustrations and item icons sit at their coordinates.

| `type` | Fields | Notes |
|---|---|---|
| `text` | `key` (lang key); `bold`, `italic` (bool, default false); `color` (`"#rrggbb"`, optional) | A paragraph; no colour = the default ink |
| `heading` | `key` | A heading line |
| `list` | `items` (1–64 lang keys) | A bulleted list |
| `illustration` | `texture` (full texture path, e.g. `pirates_n_ships:textures/gui/almanac/ship.png`), `x`, `y`, `w`, `h` | `w`, `h` > 0, `x + w` ≤ 1, `y + h` ≤ 1 |
| `item` | `item` (item id), `x`, `y`; `caption` (lang key, optional) | An unknown item fails the chapter |
| `show_me` | `scene` (Ponder scene id), `label` (lang key) | A button that plays the scene (ALM4) |
| `recipe` | `recipe` (recipe id) | A recipe panel (ALM8): a block of 116 x 62 in the flow, looked up in the client's recipe manager |
| `spotlight` | `item` (item id) | An item spotlight (ALM8): the item framed at 2x with its name, a block of 50 px in the flow; an unknown item fails the chapter |
| `spotlight3d` | `subject` (`block`, `item` or `entity`), `id` (block, item or entity type id); `caption` (lang key, optional) | A 3D spotlight (ALM10): the block, item or mob turning in a framed card, its name (the caption, else the registry name) under it; a block of 96 px in the flow; an id the subject's registry does not have fails the chapter |

Lang keys: non-empty, at most 256 characters, no whitespace. An unknown lang key is not an error (lang lives on the
client; the screen shows the raw key).

## Lang-key convention

All keys of chapter `<ns>:<path>` start with `<ns>.almanac.<path>` (slashes in the path become dots), see
`almanac/data/AlmanacLang`:

- title: `<ns>.almanac.<path>.title`
- page texts: `<ns>.almanac.<path>.p<page>.<name>`, page counted from 1, `<name>` free (`heading`, `text`, `step1`, …)

The convention is not enforced; it keeps generated chapters and other datapacks from colliding. The English text of the
mod's own keys comes from datagen next to the chapter JSON.

## Example

A hand-written chapter (ALM2's former example, shortened):

```json
{
  "title": "pirates_n_ships.almanac.cannons.title",
  "order": 10,
  "bookmark_color": "#3b3b3b",
  "icon": "pirates_n_ships:cannon",
  "pages": [
    {
      "elements": [
        { "type": "heading", "key": "pirates_n_ships.almanac.cannons.p1.heading" },
        { "type": "text", "key": "pirates_n_ships.almanac.cannons.p1.text" },
        { "type": "list", "items": [
            "pirates_n_ships.almanac.cannons.p1.step1",
            "pirates_n_ships.almanac.cannons.p1.step2" ] },
        { "type": "item", "item": "minecraft:gunpowder", "x": 0.2, "y": 0.75,
          "caption": "pirates_n_ships.almanac.cannons.p1.powder" }
      ]
    },
    {
      "elements": [
        { "type": "text", "key": "pirates_n_ships.almanac.cannons.p2.warning", "bold": true, "color": "#8b1a1a" },
        { "type": "illustration", "texture": "pirates_n_ships:textures/block/flag_jolly_roger.png",
          "x": 0.2, "y": 0.45, "w": 0.6, "h": 0.4 },
        { "type": "show_me", "scene": "pirates_n_ships:cannon_loading",
          "label": "pirates_n_ships.almanac.cannons.p3.show_me" }
      ]
    }
  ]
}
```

## The last page per player

The client reports the page it shows (`ClientAlmanac.reportPage(chapter, page)` → `AlmanacPagePayload.Report`); the
server stores it in the persistent player attachment `pirates_n_ships:almanac_progress` (kept on death and relog) and
sends it back on login (`AlmanacPagePayload.Restore`), so the Almanac opens there (`ClientAlmanac.progress()`). The page
index is the screen's, clamped to 0..9999 and not checked against the chapter's data pages. A report for a chapter the
server does not have is ignored. Server config `almanac.remember_page` (default true): off stores nothing and sends no
page.

## Markup

Every lang text the book shows (text, headings, list items, captions, button labels) may carry a small inline markup,
parsed by `almanac/client/Markup` (no `§` codes):

| Write | Shows |
|---|---|
| `**bold**` | bold (on top of the element's own `bold`) |
| `_italic_` | italic; an underscore opens only at the start of a word and closes only at its end, so `snake_case` stays as written |
| `{#rrggbb}text{/}` | coloured text; colours nest, `{/}` returns to the colour before |
| `{item:ns:id}` | the item's icon inside the line (9 px; no namespace = `minecraft`); hovering shows the item's tooltip |
| `[[ns:path]]` | a link to that chapter's first page, shown as the chapter's title (no namespace = `pirates_n_ships`) |
| `[[ns:path\|text]]` | the same link showing `text` |
| `\n` (a real line break in the lang text) | a new line |
| `\*`, `\_`, `\{`, `\[`, `\\` | the character itself |

Anything malformed (an unknown `{...}`, a bad id, an unclosed `[[`) is shown as written; an unclosed `**`, `_` or
colour runs to the end of the text. A link to a chapter the book does not have does nothing.

## The screen (ALM3)

`almanac/client/AlmanacScreen`, opened by `AlmanacClient.open(@Nullable BlockPos tome)` (null: read in hand) at the page
the player last read. A two-page parchment spread of 292 × 180 GUI pixels; each page's text box is 116 × 140 pixels
(14 lines). The layout (`almanac/client/PageLayout`) works in these pixels, so it does not depend on the window:

- **Free elements** (illustrations, item icons with their caption centred under them) sit at their unit coordinates on
  the data page's first screen page. They are obstacles: a line that would cross one takes the widest free part of its
  row when that is at least a third of the page, otherwise it continues below the obstacle. Illustrations keep their
  aspect, centred in their box; a missing texture shows a faint box and logs a warning.
- **Flowing elements** (headings bold and centred, paragraphs, bulleted lists, centred "Show me" buttons) wrap word by
  word; what does not fit spills onto continuation pages, so one data page can take several screen pages. A heading
  never ends a page alone.
- **Spreads:** every chapter starts on a left page; the right page of a chapter's last spread may stay blank. The page
  index stored as the last page (`ClientAlmanac.reportPage`) is the left page of the spread, in screen pages of that
  chapter; a stored index past the chapter's end opens its last spread, an unknown chapter the first page of the book.
- **Navigation:** the page corners (vanilla's arrows), the arrow keys and Page Up / Page Down, the mouse wheel, the
  bookmarks on the right edge (one per chapter in book order, tinted with `bookmark_color`, with the chapter's icon;
  hovering shows the title, the open chapter's sticks out further; they shrink and then form more columns when many
  chapters do not fit) and links. Escape closes. Input waits while a page turns.
- **Page turn:** the turning page narrows toward the spine, then the new page widens from it, with a darkening on the
  fold and a shadow on the page under it; vanilla's page-turn sound once per turn.
- **"Show me"** calls `AlmanacSceneOpener.open(sceneId)`; `almanac.ponder.AlmanacPonder.register()` installs Ponder's
  handler (`AlmanacPonder.show`). A known id replaces the book with Ponder's screen; Ponder keeps the book on its back
  stack, so its back button or Backspace returns to the same page, while Escape closes Ponder and the book together.
  Leaving the book for Ponder counts as closing it (the placed tome shuts; it does not reopen on the way back). An
  unknown or malformed id logs a warning and the reader stays on the page.
- An empty book (no sync yet) shows a single page saying so, without bookmarks.

### The index spread (ALM8)

A book with chapters starts with an index spread before chapter one (no bookmark, no page numbers; the navigator
counts it as its chapter 0). The left page is `IndexLayout`: one entry per chapter in book order, its icon on a tile
and its title in its bookmark colour (very light colours darkened to stay readable), filling the text box column by
column: one column while every row gets 10 px (14 chapters: rows of 10, the icon at inline size), else more columns
(20 chapters: two columns of 14 px rows with framed tiles); rows grow up to 20 px with two-line titles. A title that
does not fit its room is drawn smaller (down to 0.75), then cut with "..."; the tooltip shows the whole title. The right
page holds the book's title, the foreword (`gui.pirates_n_ships.almanac.foreword`) and "Continue where you left off:"
over a button to the spread last read (`ClientAlmanac.progress()`), or "New aboard? Begin here:" and the first chapter.
The first opening after joining (`ClientAlmanac.takeFirstOpening()`, reset on disconnect) and any opening with nothing
read yet start on the index; later openings in the session start at the page last read. Home turns to the index.
The index is never reported as the last page.

### Recipe panels and spotlights (ALM8)

Both are fixed-height blocks in the page flow (`PageLayout`): centred, never split; one that does not fit the rest of
the page moves whole to the next page, a heading right before one moves with it, and one taller than a page is an
error (`IllegalArgumentException`; the real sizes always fit). A recipe panel (`RecipeGrid`, `RecipeView`) reads the
recipe from the client's recipe manager when it is drawn, so a datapack's change shows:

- `minecraft:crafting_shaped`: the pattern in the 3x3 grid, a one-wide or one-high pattern centred;
- `minecraft:crafting_shapeless`: the ingredients in reading order and a shapeless mark (two opposed arrows) above the
  result;
- `minecraft:smelting`, `blasting`, `smoking`, `campfire_cooking`: the input over a flame;
- `minecraft:stonecutting`: the input alone;
- any other type: "Made another way" and the result; a missing recipe: "This recipe is not in the world".

An ingredient with several items (a tag) cycles through them once a second; every slot and the result have the
item's tooltip, the result shows its count. The mod has no recipe types of its own (the Harbor Market and Ship's
Provisions are JEI pages, not recipes). A spotlight draws the item at 2x in a framed card and its name in bold under it.
The pieces come from `textures/gui/almanac/panels.png` (`tools/gen_almanac_textures.py`, UVs in `AlmanacPanels`).

### 3D spotlights (ALM10)

A fixed-height block like the ones above: a card of 96 x 84 (narrower on a page narrower than that) centred at the
top of a 96 px block, the name in bold on the line under it; never split. The card is the item spotlight's frame
family, larger (`panels.png` at 0,128, `AlmanacPanels.SPOTLIGHT_3D_*`). `Spotlight3dRenderer` (client, one per open
screen; the models are built on first sight and dropped when the screen closes) draws the model inside the card's rim
(4 px), clipped there with a scissor:

- `block`: the block's default state, its block model (when its render shape is a model) and its block entity's
  renderer on a block entity made for the card and never placed (the capstan's bars, the helm's wheel, the cannon's
  barrel, the swivel gun); a two-high block (a door) shows both halves. So a block shows as it stands in the world,
  closed when its default state is closed.
- `item`: the item's model as an item frame shows it (`ItemDisplayContext.FIXED`).
- `entity`: a client-side instance of the type, made once per screen and never added to the level, facing the reader
  with its head straight (it follows nothing), drawn through the entity render dispatcher as the inventory draws the
  player (a GeckoLib mob through its own `GeoEntityRenderer`). Its tick count runs with the screen, so a mob whose
  idle animation plays when it stands still plays it here.

Every model is measured once (its vertices, untransformed) and drawn turning about its vertical axis through its
centre at 20 degrees a second (smooth with the partial tick), leaning 20 degrees toward the reader, scaled so the
circle it sweeps and its height stay inside the card (`Spotlight3dView`, so the kraken comes out small and a sword
large), lit as the inventory lights entities, full bright, at z 150 above the page (no polygon offset needed: the model
never shares a plane with the page). While a page turns the card shows without its model. Hovering the card shows the
registry name as a tooltip. A model that fails to build or draw is logged once and the card stays empty.

Placeholder textures come from `tools/gen_almanac_textures.py` (standard library; `textures/gui/almanac/book.png` and
`bookmark.png`, `AlmanacTexturesTest` fails while the committed files differ from a fresh run); ART14 replaces them.

Client config, section `almanac_screen`:

| Key | Default | Meaning |
|---|---|---|
| `page_turn_ticks` | `8` (0–40) | Length of the page-turn animation; 0 turns at once |
| `page_turn_sound` | `true` | Vanilla's page-turn sound on every turn |
| `scale` | `1.0` (0.5–2.0) | Size of the book; always shrunk to fit small windows |

## Scenes

"Show me" scenes are [Ponder](https://github.com/Creators-of-Create/Ponder) scenes (ALM4). Ponder and Flywheel ship
inside our jar (jar-in-jar on both loaders, docs/releasing.md); everything of ours lives in
`common/.../almanac/ponder/` and runs on the physical client only.

- **Registration.** `AlmanacPonderModule.initClient()` calls `AlmanacPonder.register()`, which adds
  `AlmanacPonderPlugin` to `PonderIndex` during mod construction (NeoForge) or the client entry point (Fabric). Ponder
  registers every plugin's scenes once loading completes (NeoForge `FMLLoadCompleteEvent`, Fabric `CLIENT_STARTED`).
  No loader code of ours is involved.
- **Ids.** `AlmanacScenes.ALL` lists every scene as plain data: its id (what a chapter's "Show me" element carries),
  the item it is registered for (the Ponder key, "hold W" over the item, lists it), and its schematic (always the
  scene's own id). An item with two scenes lists them in this order. The scenes (all ids `pirates_n_ships:`):

  | Scene id | Item (Ponder key) | Schematic size | Length | What it shows |
  |---|---|---|---|---|
  | `cannon_loading` (ALM4) | `cannon` | 13×8×13 | 30 s | The gun run out at a gun port to port, loading powder and shot, aiming, firing, recoil. |
  | `ship_assembly` (PND1) | `helm` | 13×8×13 | 40 s | A hull on the water, the helm placed, the connected blocks outlined as one ship that then rolls on the sea, terrain left out, a barrel placed aboard joining it, disassembly through the ship screen with the heading rounded to a quarter turn. |
  | `steering` (PND1) | `helm` | 13×7×13 | 37 s | Taking the wheel, the wheel turning (the helm's block entity) and the rudder angle it gives (35° at three quarters of a turn), the rudder needing way, a helmsman assigned with the whistle steering for a course mark, then the boat sailing part of its turning circle to starboard (not to scale). |
  | `sails_and_winch` (PND1) | `sail_winch` | 13×15×13 | 39 s | Mast, the two yards and the rule that pairs them, the cloth's area, the winch's cycle furled, half, full (the real cloth renderer hoisting), the wind arrow and the cloth drawing, reefing to half in a strong wind, trimming one sail at its yard, the crew at the winch. |
  | `anchor_and_capstan` (PND1) | `capstan` | 13×8×13 | 39 s | The stowed anchor where the hull-side rule hangs it, letting go (falling at 4 blocks/s, the chain running out), holding in the wind, dragging, the too-deep refusal, weighing (2.5 blocks/s), then a crew member at the capstan on the whistle: the bars turning (the synced turning of CAP2) and the hand walking round the drum by the real `CapstanWalk`. |
  | `pumps_and_flooding` (PND1) | `bilge_pump` | 13×8×13 | 34 s | A dry hold, a breach below the waterline, the flood rising row by row, the pump's handle working against the open breach, the hull patch closing it, the hold drained, the crew's "Man the pumps". |
  | `hull_repair` (PND1) | `hull_patch` | 13×8×13 | 23 s | A breach, the recipe, aiming at the hole's edge from inside, the patch block closing it at once (no repair time), the water left inside, where a patch goes. |
  | `mooring` (PND1) | `mooring_ring` | 13×9×13 | 32 s | Coming alongside a quay, counting as moored within a port's 32 blocks, a grappling line thrown onto the quay and tied off at the ship's ring to hold her, the same from the quay's ring, casting off, cleats. There is no separate mooring-rope mechanic. |
  | `cargo_and_weight` (PND1) | `cargo_crate` | 13×8×13 | 32 s | The assembly ballast floating the empty ship level, crates placed aft and filling through their `load` states, the ship trimmed by the stern and lower, restowed amidships and level again (the ballast counts containers empty), a laden ship slower, the load levels. |
  | `crew_orders` (PND2) | `captains_whistle` | 13×8×13 | 38 s | Hiring at the harbor master's desk (the master behind it, the recruit appearing on the moored ship's deck), the order wheel drawn from the real `WhistleOrder` entries and icons in `RadialLayout`'s order, a hand assigned with the whistle walking to the winch and working it, a free hand taking the unmanned cannon from the job board on "Load!" (the gun's real `load` state, the load pose), "Fire at will" with the 15° arc and the aim pose, "Release crew", the ship screen at the helm. There is no "all hands" order in the game; the scene shows "Release crew" instead. |
  | `boarding` (PND2) | `boarding_plank` | 15×8×13 | 37 s | Two boats lying on the water with gangway gaps facing, the grappling hook thrown onto the pirate boat under the Jolly Roger, the line hauling her alongside, the boarding plank laid from our deck edge at the gangway as the real two-cell run of `BoardingPlankBlock` states that `PlankRun` lays for this gap, crossing, a few exchanges with her pirates (their melee telegraph, your clicks, a hurt flash), the capture rule, piracy and prize money, the plank breaking when the hulls part. |
  | `flags_and_allegiance` (PND2) | `jolly_roger_flag` | 15×9×13 | 39 s | A two-block pole in a flag pedestal (FLG3; every click goes to the pedestal, which works the pole), the Jolly Roger hoisted through the real `FlagpoleMachine` (the cloth runs up the pole), which flag counts, a navy patrol whose soldier aims at the Jolly Roger, a navy flag hoisted as false colours (the soldier lowers his musket), being caught, a manned crow's nest on the navy side, striking the colours, a banner with patterns as a custom flag. |
  | `crows_nest` (PND2) | `crows_nest` | 13×14×13 | 35 s | The nest on a mast, sloped and hung ratlines up to its rim, stepping in, a hand posted with the whistle (put there at once: crew plan no climbs), the 3-second scan, the call "two points off the starboard bow, 140 blocks" drawn at that bearing (checked against `Bearings`), what he calls and remembers, a player keeping the watch, a flagpole standing in the nest under a merchant flag (FLG3, the nest's `pole` state). |
  | `ships_bell` (PND2) | `ships_bell` | 13×9×13 | 24 s | The wall mount on a deckhouse's forward wall and the post mount on the foredeck, a ring from the front (swinging away from the striker) and from the side (half the swing) through the bell's synced ring start and strike, no other meaning (no watch, no order, the crew does not ring it), the raid alarm of navy outposts, the recipe. |
  | `galley_and_provisions` (PND2) | `pantry` | 13×8×13 | 32 s | The galley below deck opened by a cutaway, the pantry stocked, the water barrel filled by two buckets through its real fill levels, dawn's rations, two hands sitting down at the pantry's meal seats (`MealRules`) in the eating pose, hunger and thirst, rum, scurvy and the lime, spoilage. |
  | `hammocks_and_rest` (PND2) | `hammock` | 13×8×13 | 26 s | The crew's berth below deck opened by a cutaway, two hammocks between fence posts, a bunk per hammock, two hands turning in at nightfall and lying where the hammock seat puts them (`HammockSeat.spot`, `SleepAxis`) in the sleep pose, dawn and the morale rule, duty at night, a player sleeping in a hammock, the sea cot. |
  | `swivel_gun` (PND2) | `swivel_gun` | 13×8×13 | 29 s | The gun on a fence post on the foredeck, powder and a cannonball through its real `load` states, the gun following the look through its block entity's yaw and elevation within 30° down and 45° up, firing from `SwivelRules.muzzle`, weaker than the cannon, chain shot and grapeshot refused, a hand firing it on the whistle. |
- **Sets (PND6a).** A scene plays on a believable piece of ship or harbour that is whole from every side and from
  above (Ponder lets the watcher drag the view round): the ship set library `art/structures/ponder/_ship.py` builds a
  small vessel in the shipped sloop's hull language (keel, a floor one narrower than the sides, dark oak sides with the
  wale under the deck, a spruce deck, our dark oak bulwark with its cap rail, stem head and bowsprit, a transom with name
  boards and a rudder post) with its parts (mast and yards by the yard rule, hatch and coaming, gun port, stern windows,
  bulkheads, frames, holds with cargo, coils, lanterns), and `_sea.py`'s `sea_floor` lays a sandy seabed with gravel,
  rocks, seagrass and kelp. The eight PND1 scenes use it (PND6a), and so do the other fifteen (PND6b): boarding and
  flags on two boats lying on the water (15 wide), the crew orders and the ship's identity at a stone quay in the
  village palette with the harbor master's desk, the railings at a pier, the oars on a cutter, the galley and the
  hammocks below deck behind a cutaway, the bell on a deckhouse. A set is 13 blocks square (15 for the two-boat scenes
  and the railings' longer hull), the view scaled (`scaleSceneView` 0.5 to 0.75) so set and text stay on the screen.
- **Cutaways (PND6a).** The watcher-side walls and decks are real blocks. When the action is inside, the scene opens
  the set with `SceneKit.cutaway(scene, selection)` (Ponder's `hideSection` fade, then the cells set to air so water
  beside them draws a clean face) and closes it with `SceneKit.restore(scene, cut)` (`restoreBlocks` and a fade back in)
  when the action is over: whole at rest, open while it matters. Both leave a marker in the schedule (`SceneKit.Hidden`,
  `SceneKit.Restored`), so `SceneViewTest` knows which blocks are out of the picture at which moment: a point behind a
  wall that is not cut at that time still fails, and `theCutawayIsWhatOpensTheHold` proves the pump scene fails without
  its cut. A ship that moves (assembly, mooring, cargo) is her cells exactly (`SetShip`, the Java twin of `_ship.py`'s
  vessel, kept in step by `SetShipTest`), never the sea round her.
- **Supports (PND6a).** `tools/check_structures.py` checks every structure of the mod for attached blocks that hang on
  nothing and directional blocks that face the wrong way (art/README.md "Ponder sets (PND6a)"); the Ponder sets have no
  finding, the findings in the world's structures are listed in `tools/support_baseline.txt` for the packages that own
  them.
- **Opening one.** `AlmanacPonder.show(ResourceLocation id)` (client thread) opens exactly that scene for one of our
  scene ids, every scene of the item for an item id (ours and other mods'), and logs and ignores anything else
  (returns false, no crash). This is the hook the Almanac screen's "Show me" button calls (ALM3).
- **Text.** Every line is Ponder *shared text* with an explicit key (a `SceneLine`: `CannonLoadingText.Line`, the
  per-scene enums of `ShipSceneText` and `CrewSceneText`; `SceneText.ALL` lists every scene's title and lines), not Ponder's
  numbered `text_1, text_2…` (those follow call order, so a reordered scene would swap translations). Lang keys:
  `pirates_n_ships.ponder.shared.<scene>.<line>` and the title `pirates_n_ships.ponder.<scene>.header`; datagen writes
  the English (`AlmanacPonderModule.gatherData`). Ponder only uses the code's English defaults in its editing mode.
- **Truth to the code.** A scene drives the real blocks: the cannon scene steps `CannonBlock.LOAD` through
  `CannonLoad` (empty, powder, loaded, empty) and the elevation through `CannonBlockEntity`, and puts the muzzle flash
  where `CannonRules.muzzle` puts the muzzle. The ship scenes do the same where the game has a state to show: yard
  trims and the cloth geometry from the yard rule, the helm's wheel angle, the capstan's phases and synced bar turning,
  the crew member's walk (`CapstanWalk`), the anchor's hawse (`HullSide`) and speeds, the pump's pumping flag, the
  `hull_patch` block, the crates' `load` states.
- **What Ponder cannot show as the game does** (PND1): a moving ship is a Ponder section moved by element transforms,
  not Sable (assembly's roll, the turning circle, coming alongside, trim and draft under cargo, to be seen rather than
  measured); flood water is water blocks a row at a time (the game draws a smooth flat surface); the anchor chain is a
  column of chain blocks (the game draws a catenary from the hawse, which needs a ship); the grappling hook is an item
  on a drawn arc and the line a Ponder line (the hook entity needs its thrower). The sail's cloth bellies with the
  client's real wind, so the scene's wind arrow takes that wind's side; on land a wind along the yards makes the cloth
  luff. Items in storyboards are looked up by id (`SceneKit.item`), so `PonderStoryboardsTest` can build every
  storyboard headless.
- **Server-side state in a scene** (PND2). Ponder has a client-side world and no server, so a scene writes what the
  server would sync: entity animation state (a crew member working, resting, eating, a station pose; a duelist's melee
  phase; a musketeer aiming) through the entity's own synced data, and block entity state (a flag at its pole head, a
  bell's last ring) through the tag the block entity's sync uses (`SceneKit.editBlockEntity`). The private accessors
  and tag keys are read by name (`SceneSync`; `PonderStoryboardsTest` resolves every one). Flags change through the
  real `FlagpoleMachine` (`SceneFlags`). Our blocks' states are set while the scene runs (`SceneKit.setLater`), never
  while the storyboard is built (no registry headless). Ponder pauses the game in single player, so anything the game
  times by the game clock (a flag's hoist, a bell's swing) is re-timed every scene tick to have started that many ticks
  ago.
- **What the PND2 scenes cannot show as the game does:** there is no "all hands" order, so the order scene shows
  "Release crew"; crew have no boarding order, so the boarding scene shows only the player's part (the player is never
  drawn, only the clicks); the pirates' blows are their melee telegraph without a server-side duel; a ship under way,
  the haul alongside and a navy patrol's reaction are shown, not simulated; night and dawn are a clock icon (Ponder has
  no time of day); the lookout's call is a fixed example; sounds are not played. A steering course from the whistle or
  the ship screen is not in the game yet (the steering scene says so).

### Adding a scene

1. **Schematic.** Write a BuildSpec generator `art/structures/ponder/<scene>.py` (pattern:
   `art/structures/ponder/ship_assembly.py` on the ship set `_ship.py`; y 0 is the base plate Ponder fades in first,
   keep it a full square; every set whole from every side, cut open with `SceneKit.cutaway` only while the action is
   inside) and
   run `python3 tools/build_structures.py ponder/<scene>`. The pipeline writes the schematic
   (`art/schematics/structures/ponder/<scene>.schem`), two renders (`art/renders/structures/ponder/<scene>.png` from
   the south-east and `<scene>_nw.png` from the north-west, the default camera's side) and,
   for the `ponder` group, the NBT to `common/src/main/resources/assets/pirates_n_ships/ponder/<scene>.nbt`, where
   Ponder loads it from. Commit them all.
2. **Storyboard.** A class like `CannonLoadingScene` with `static void program(SceneBuilder, SceneBuildingUtil)`;
   its first call is `scene.title("<scene>", "<English title>")`, so the scene id is `pirates_n_ships:<scene>`.
3. **Text.** Its lines and title as plain data (an enum implementing `SceneLine`, like those of `ShipSceneText` and `CrewSceneText`),
   added to `SceneText.ALL`; `AlmanacPonderPlugin.registerSharedText` registers and `AlmanacPonderModule.gatherData`
   writes them; run `./gradlew :neoforge:runData`.
4. **Plugin entry.** Add the scene to `AlmanacScenes.ALL` (id, item, schematic) and its storyboard to
   `AlmanacPonderPlugin.STORYBOARDS`.
5. **"Show me".** A chapter's "Show me" element names the scene id `pirates_n_ships:<scene>`.
6. **Tests.** `AlmanacScenesTest`, `AlmanacPonderPluginTest`, `PonderSchematicsTest` and `PonderStoryboardsTest`
   pick the new scene up from `AlmanacScenes.ALL` (the last builds the storyboard headless: its id, 20 to 40 s of
   idles, keyframes, every line said; name the class `<CamelCaseId>Scene`); add the positions your storyboard relies
   on to `PonderSchematicsTest`.
   The scene itself plays only in a client: add its checks to the Ponder playtest.

## The chapter source (ALM6)

The mod's own chapters are written for the player in `docs/almanac/<nn>-<chapter>.md`, one file per bookmark, in the
Almanac's voice (a ship's master addressing a new hand). `docs/guide.md` is the human's testing and reference guide and
is not read by the Almanac (the playtests keep using it). Two steps after every change to `docs/almanac/`:

```
python3 tools/gen_almanac.py        # docs/almanac/ -> common/src/datagen/almanac/chapters.json (+ illustrations)
./gradlew :neoforge:runData         # intermediate -> data/pirates_n_ships/almanac/chapters/*.json and en_us.json
```

A chapter file:

```
---
id: sailing                          # chapter id pirates_n_ships:<id>; the file is <nn>-<id with - for _>.md
title: Sailing                       # heading on the first page and the bookmark's tooltip
order: 40                            # book position; must rise in file name order
icon: yard                           # bookmark item (no namespace = pirates_n_ships)
color: #2f5d7c                       # bookmark colour
illustrations:                       # every illustration the chapter shows, with its box (unit square)
  - yard: 0.05 0.09 0.9 0.35
---
Text before the first "##" goes on the first page, under the title.

## Square sails                      # every "##" starts a page with that heading
illustration: yard                   # places a declared illustration on this page
show_me: sails_and_winch | Show me: rigging a sail     # a "Show me" button here; label optional ("Show me")
contents:                            # a list linking every other chapter in book order (the welcome chapter)
{spotlight:helm}                     # an item spotlight (ALM8; a line of its own; no namespace = pirates_n_ships)
{spotlight3d:entity:shark|The shark} # a 3D spotlight (ALM10; a line of its own; kind block, item or entity)
{recipe:helm}                        # the recipe panel of one of our recipes (ALM8; a line of its own)
```

- **Front matter:** `key: value` lines between `---` lines (a small subset of YAML, read with the standard library),
  quotes optional; `illustrations` is a list of `- name: x y w h`. Required: `id`, `title`, `order`, `icon`, `color`.
  Unknown keys stop the script. The chapters are written in file order; the welcome chapter must come first.
- **Pages:** the first page opens with the title as a heading and the text before the first `##`; every `## Heading`
  starts a new page (a chapter with no text before its first `##` puts that subsection on its first page). The screen
  continues pages that overflow. `###` and deeper headings stop the script.
- **Blocks:** a paragraph (lines joined) becomes `text`; `- ` lines one `list` (indented lines continue an entry, at most
  64 entries); `1. ` lines one `text` per step with the number in bold; a `> ` paragraph is a tip in green ink
  (`#2e6a24`), a `>! ` paragraph a warning in red ink (`#9a1c14`), both as the text element's `color`. Tables stop the
  script (the screen has none).
- **Directives** (a line of their own, in flow order): `illustration: <name>` places one of the chapter's declared
  illustrations (one per page; every declared one must be placed); `show_me: <scene id> [| label]` adds a "Show me"
  button where it stands (no namespace = `pirates_n_ships`; a scene that does not exist yet logs a warning in the
  client and the reader stays on the page); `contents:` adds the Contents list.
- **Blocks (ALM8),** a line of their own in flow order: `{spotlight:<item id>}` (ours must exist) and
  `{recipe:<recipe id>}`, which must be one of our recipes in `common/src/generated/resources/data/pirates_n_ships/recipe/`
  (the script stops otherwise; run `./gradlew :neoforge:runData` after adding a recipe). Inside a paragraph they stop
  the script. Content rules, checked by `AlmanacGuideTest`: every recipe of ours has exactly one panel, where its
  block or item is introduced; every chapter's first page has its plate (an illustration) and a spotlight. Write
  short paragraphs (at most about 60 words, one idea each); exact numbers and edge cases belong in `docs/guide.md`.
- **3D spotlights (ALM10),** a line of their own: `{spotlight3d:<kind>:<id>}` or `{spotlight3d:<kind>:<id>|<caption>}`,
  kind `block`, `item` or `entity` (no namespace = `pirates_n_ships`). Our ids must exist: blocks and entity types by
  their `block.`/`entity.` lang names (`tools/almanac_lib.py`, `load_registry`), items as above; a vanilla id must be
  in `VANILLA` in `tools/gen_almanac.py` (add it there; `AlmanacGuideTest` checks it against the game's registries).
  The caption is plain text (no markup) and replaces the registry name under the card. An unknown kind or id, an
  empty caption or an inline use stops the script. Use one where a turning model says more than the plate, at most
  one per page; `AlmanacGuideTest` checks the ids, the captions and one a page.
- **Markup:** the text is the screen's markup as written (see "Markup" above), checked by the script: balanced `**`,
  closed `{#rrggbb}…{/}`, `{item:ns:id}` with a full id (ours must exist: `tools/almanac_lib.py` lists our registered
  items from the lang and the item models, GUIDE2), `[[ns:chapter|text]]` links only to chapters
  of the book; markdown italics (`*x*`), code spans, markdown links and stray braces stop it. Escape a literal `*`, `{`,
  `[[` or a word-edge `_` with a backslash. Name an item with its icon where it is first named:
  `{item:pirates_n_ships:helm}**helm**`.
- **Voice:** no config keys, commands, mod or package ids in the main chapters; `AlmanacGuideTest` fails on them.
  The appendix "The Quartermaster's ledger" (`ledger`) is the one chapter for server owners, with the main settings
  and the commands. Every fact must be true in the code; check numbers against the config defaults.
- **The intermediate** `common/src/datagen/almanac/chapters.json` holds every chapter in the file format above
  (`body`) and a `lang` map from each key to its English text. It is no resource and not shipped. Datagen
  (`almanac/data/AlmanacChapterProvider`, found by walking up from the data run's working directory) parses every
  chapter with the chapter codec (so a bad item id fails the data run), checks that every key has a text and writes the
  chapter files and the lang. `python3 tools/gen_almanac.py --no-images` skips the illustrations (fast);
  `--out FILE` writes the intermediate elsewhere (the staleness test).
- **Lang keys** follow the convention: `pirates_n_ships.almanac.<chapter>.title`, `.p<page>.heading` (`heading2` for
  a second heading on a page), `.text<n>`, `.list<n>_<entry>`, `.show_me<n>`.
- **Illustrations:** `ILLUSTRATIONS` in the script maps a texture name to a render in `art/renders` and the panel of it
  to use (fractions; a render sheet often holds several views and labels). The script keys out the panel's flat
  background (its corner colour), trims it to the model, scales it to at most 256 × 160 pixels (box filter, standard
  library PNG reader and writer) and writes `common/src/main/resources/assets/pirates_n_ships/textures/almanac/<name>.png`;
  a chapter declares the ones it shows with their boxes. An entry no chapter shows stops the script, and textures not
  in `ILLUSTRATIONS` are deleted.
- **Tests:** `tools/test_gen_almanac.py` (front matter, blocks, directives, markup checks, the real source builds; run
  by JUnit), `AlmanacGuideTest` (the committed intermediate is a fresh run; one chapter per source file in file order,
  welcome first and "Not yet charted" last; the generated files and lang match it; pages parse with the codecs; every
  key, item icon, link target and illustration exists; no technical words outside the ledger; illustrations under 2 MB;
  the whole book under 512 KB on the wire, it is about 36 KB) and `AlmanacDataGameTests` (every chapter loads in a
  server, parsed with our items registered; the Contents link every chapter).
