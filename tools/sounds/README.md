# Sounds

Every sound file of the mod comes from `manifest.json` here and is converted by `tools/convert_sounds.py`
(docs/design.md §16, "Sound pipeline"). The converted `.ogg` files live in
`common/src/main/resources/assets/pirates_n_ships/sounds/` and are committed; the source files are not.

## Adding a sound

1. Drop the source file (mp3, wav, ...) into `raw_sound/` at the repository root (subfolders are fine, e.g.
   `raw_sound/sword/`). The folder is git-ignored. Not every raw file has to be in the manifest: files nobody needs yet
   simply stay there.
2. Add an entry to `manifest.json`:
   - `source`: the file path relative to `raw_sound/` (e.g. `sword/dragon-studio-sword-slice-393847.mp3`)
   - `target`: the path under `assets/pirates_n_ships/sounds/`, lower case, ending in `.ogg` (e.g. `combat/musket_shot.ogg`)
   - `kind`: `music` (stays stereo, normalised to about -18 LUFS) or `effect` (made mono so Minecraft can play it
     positionally, about -16 LUFS)
   - `event`: the sound event the file belongs to (e.g. `combat.melee.swing`). Several files may share one event
     as variants (`swing1.ogg` ... `swing4.ogg`); the game picks one at random each time.
   - `title`, `author`, `url` (the page you downloaded it from) and `license`; optionally `collection` (an
     album or collection page, listed in the credits)
   - optionally `start` and `duration` (seconds, both together) to cut a short variant out of a longer source;
     several entries may cut different stretches of one file (e.g. `ship/creak_1.ogg`, `ship/creak_2.ogg`). The cut
     gets a short fade in and out. After changing a cut, convert with `--force`.
   - optionally `loop` (seconds, with `start` and `duration`): the cut becomes a seamless loop of exactly `duration`
     seconds, its tail crossfaded into its head, normalised with one fixed gain (e.g. `ambient/shore_lap.ogg`).
   - optionally `pending: true` with a `search`: a sound the mod already plays whose source still has to be
     downloaded. While its source is missing it is skipped, its event stays silent (no `sounds.json` entry yet) and the
     credits list it under "Still to download" with the search. Once the file is converted, fill in title, author and
     url, drop `pending` and add the file to its event's `data.sounds(...)` entry.
   - `author` and `url` may be `TBD` while the source page is unknown; the script warns and the credits flag it.
   Only use files whose license allows use in a mod (Pixabay Content License, CC0, CC-BY with credit, our own recordings).
3. Run `python3 tools/convert_sounds.py` (or `python3 tools/convert_sounds.py <other raw folder>`). It needs `ffmpeg`;
   if that ffmpeg has no libvorbis encoder (Homebrew's ffmpeg 8 doesn't), also `oggenc` (`brew install vorbis-tools`).
   Targets newer than their source are skipped; `--force` converts everything again. The script also rewrites
   `docs/credits.md`.
4. Use the file in a sound event: `ModRegistry.sound("my.event")` and a `data.sounds(...)` entry in the module's
   `gatherData` (name `pirates_n_ships:combat/musket_shot`, `SoundEntries.file(name).stream()` for music), then run `./gradlew :neoforge:runData`.
   The JUnit test `SoundResourcesTest` fails if a generated entry points at a file that does not exist or a manifest file is not a sound of its event.
5. Commit the `.ogg`, `manifest.json`, `docs/credits.md` and the generated `sounds.json`.

Very short effects (under about half a second, like `pistol_empty`) are too short for a loudness measurement, so
loudnorm leaves their level roughly as it was.
