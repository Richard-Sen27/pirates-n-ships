# Store page: Modrinth and CurseForge

**Maintainer notes (do not paste this part).** One description for both platforms: paste everything below the
line "PASTE FROM HERE" into the Modrinth description and the CurseForge description (CurseForge: switch the editor
to Markdown first). Run `python3 tools/check_release_texts.py` after any edit; it holds the page to every rule below.

**What the page is for** (the human, 2026-10-19): it is not the feature list, it should make a player want to download
the mod and give it a go. So it is short, in the second person, a banner per section and a few sentences of one scene
from play under each. The full list lives in [`docs/features.md`](../features.md), linked from the page as
"Everything she can do"; add new features there, and to the page only when a section's scene changes.

**Voice rules** (enforced on the pasted part by `tools/check_release_texts.py`):

- **Under 450 words.** Everything after the marker counts except image links, link targets and Markdown marks.
- **Scenes, not lists.** No bullet or numbered list longer than three items. Each section is two to four sentences
  of one moment at sea.
- **Every section opens with the player doing something:** its first sentence starts with "You"/"Your" or with an
  imperative verb from the checker's list (`OPENING_VERBS`; add a verb there when a new section needs one).
- **Banned, because they read as machine-written:** "immersive", "seamless(ly)", "robust", "comprehensive",
  "experience" (as a noun, so the word is banned outright), "whether you're", "look no further", "dive into",
  "elevate", "unleash", "welcome to", "in this mod", rhetorical questions (no `?` in the prose), adjective triplets
  ("fast, fun and deep": three bare words joined by commas and "and"/"or"), and em-dashes.
- **No internal names:** never a work-package id, "GameTest", "playtest", "agent", "package" or "TODO".
- **Italics only for in-game names** (`*Sail Winch*`): every italic span must be one of the mod's item, block, mob or
  effect names; use bold for emphasis.

**Images.** The banners are PNGs under `docs/release/images/`, built by `tools/store_banners.py` (see
`docs/releasing.md`, "Store banners") and referenced by absolute raw URLs on `main`:
`https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/<name>.png`. The checker
fails on an image link that is not such a URL or whose file is not committed. Commit and push the banners to `main`
before pasting the page, or the stores show broken images.

- **Modrinth** renders `![alt](https://…)` in the description from any https host.
- **CurseForge**, Markdown editor: `![alt](https://…)` with an absolute URL is the form to use. HTML (`<img>`,
  `width`, `<details>`, `<br>`, comments), tables and task lists are dropped or mangled, so the page has none. If the
  CurseForge preview shows a broken image (its proxy refuses a host now and then), upload the banners in the
  project's Images tab and swap the URLs for the ones CurseForge gives there, for that platform only.
- Relative links break on both stores; every link is absolute.
- The gallery screenshots (the README's "Screenshots" list) go into each platform's gallery as before; the banners
  are cut from the same shots once they exist.

**Version line.** "Get aboard" names the release state (0.1.0 is the first public release, the human, 2026-10-10).
Update it with each release.

PASTE FROM HERE

---

![Pirates 'n' Ships](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/hero.png)

You lay a keel of planks in the shallows, set a *Helm* on her deck and use it. The blocks lift off the sand as one
ship and rock on the swell. You let out the sail, take the wheel and feel her heel into the first gust.

## Build her

![Build her](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/build.png)

Build her from whatever blocks you have: an oak hull, a glass cabin, a hold stacked with crates. Use
the helm and she floats, dry below the waterline and a little deeper with every crate. Sneak at the helm and she
turns back into blocks.

## Sail her

![Sail her](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/sail.png)

Turn her bow off the wind and the canvas fills. A squall comes up from the west, so you reef at the *Sail Winch*
before the gust lays her over. Hold the wheel, watch the compass and ride the swell home.

## Keep her afloat

![Keep her afloat](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/afloat.png)

Take a cannonball below the waterline and you hear it before you see it. The sea pours into one compartment, then the
next, and she lists. Put a hand on the *Bilge Pump*, nail a *Hull Patch* over the hole, and she rights
herself, slowly.

## Crew and orders

![Crew and orders](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/crew.png)

Hire hands at a harbour master's desk and they follow you aboard. Blow the *Captain's Whistle* and they run to the
winch, the pump or the guns; idle hands find work by themselves. Feed and pay them, or they remember it
at the next port.

## Guns and blades

![Guns and blades](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/guns.png)

Run out the guns, load powder, then shot, and let the broadside go. The *Grappling Hook* hauls her alongside and you
cross with a *Cutlass* in hand. Her captain feints and parries: watch his blade and answer on the beat.

## The coast

![The coast](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/coast.png)

Follow the coast to seafarer villages, where the shipwright builds to order. Further out,
pirates guard their island camps and navy patrols hunt the wanted. On a stormy night far from land, the *Kraken*
finds your hull.

## The Captain's Almanac

![The Captain's Almanac](https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/almanac.png)

Open the *Captain's Almanac* you carry from your first day, with the recipes on its pages. Press **Show me** and a
little model ship acts the lesson out.

## Get aboard

1. Install the mod and its dependencies on client and server.
2. Open the Almanac at "Your first ship".
3. Lay a hull in the water, place a helm and use it.

This is the first release: report what you find on the
[issue tracker](https://github.com/Richard-Sen27/pirates-n-ships/issues).
[Everything she can do](https://github.com/Richard-Sen27/pirates-n-ships/blob/main/docs/features.md) is on GitHub.

**Needs:** Minecraft 1.21.1 on NeoForge or Fabric (with [Fabric API](https://modrinth.com/mod/fabric-api) and
[Forge Config API Port](https://modrinth.com/mod/forge-config-api-port)), [Sable](https://modrinth.com/mod/sable),
[GeckoLib](https://modrinth.com/mod/geckolib) and the
[Player Animation Library](https://modrinth.com/mod/player-animation-library); [JEI](https://modrinth.com/mod/jei)
optional.

**Licence:** PolyForm Noncommercial 1.0.0, [source on GitHub](https://github.com/Richard-Sen27/pirates-n-ships).

**Credits:** music and sounds by Pixabay artists, physics by Sable;
[the full list](https://github.com/Richard-Sen27/pirates-n-ships/blob/main/docs/credits.md).
