"""Converts the source sounds listed in tools/sounds/manifest.json to Ogg Vorbis and writes docs/credits.md.

Usage (from the repository root, needs ffmpeg on the PATH or in /opt/homebrew/bin; when that ffmpeg is built
without libvorbis, as Homebrew's ffmpeg 8 is, oggenc from vorbis-tools encodes instead: brew install vorbis-tools):

    python3 tools/convert_sounds.py [RAW_DIR] [--force] [--only TEXT]

RAW_DIR defaults to raw_sound/ (git-ignored; the human drops the downloaded mp3 files there).
Output: common/src/main/resources/assets/pirates_n_ships/sounds/<target> for every manifest entry.
Music stays stereo, effects become mono (Minecraft plays only mono sounds positionally). Loudness is normalised
with ffmpeg's loudnorm filter. A target newer than its source is skipped unless --force is given. docs/credits.md
is always rewritten from the manifest, even when the raw files are missing.

Manifest entry fields: source (path relative to RAW_DIR, subfolders allowed), target (path under sounds/), kind
(music or effect), event (the sound event the file belongs to; several entries may share one event as variants),
title, author, url, license, and optionally collection (a Pixabay collection or album page, listed in the credits).

Optional cut fields, for taking several short variants out of one source file: start and duration (seconds, both
together). The cut gets a short fade in and out so it never clicks; loudness is normalised after cutting. The
up-to-date check only compares file times, so run with --force after changing a cut.

Optional loop field (seconds, with start and duration): the cut becomes a seamless loop of exactly duration seconds.
The script reads loop seconds more than duration and crossfades that tail into the head with equal-power curves, so
the end of the file runs on into its start without a click or a gap; no fade in or out. Loops are normalised with a
fixed gain from a first measuring pass (two-pass loudnorm, linear), so the level at the seam does not jump.

Optional lufs and true_peak fields (numbers) replace the integrated-loudness target and the true-peak ceiling of the
kind for one entry (AUD3: a bed that must sit under another sound, a loop whose peaks cap its gain). They only apply
on a re-conversion, so run with --force after changing them.

Optional limit field (dBFS, loops only): the loop gets the plain gain that lifts its measured loudness to the lufs target
(loudnorm's linear mode stops short when the true-peak ceiling is hit), then a brick-wall limiter at this level takes
the few peaks above it.

Optional compress field (loops only): acompressor options (for example "threshold=0.03:ratio=4:makeup=1") applied
before the loudness step, for a bed whose peaks are far above its body.

Optional pending field (true): a sound the mod already plays but whose source the human still has to download. While
the source is missing the entry is skipped (no error); its event stays silent. The credits list it under "Still to
download" with the search field (the recommended search on the source site) instead of a credits row. Once the file
is in RAW_DIR it converts like any other entry; then fill in author, url and title and drop pending.

Besides manifest.json every other tools/sounds/*.json with the same shape is read too, in name order (village.json:
the coast, the tavern and the villagers' voices), so a feature's rows stay in a file of their own.

author and url may be the placeholder TBD while the source page is not known yet: the conversion runs, the script
prints a warning, and the credits show TBD with a warning line.
"""
import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

sys.dont_write_bytecode = True  # no __pycache__ next to the tools

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "tools" / "sounds" / "manifest.json"
SOUNDS = ROOT / "common" / "src" / "main" / "resources" / "assets" / "pirates_n_ships" / "sounds"
CREDITS = ROOT / "docs" / "credits.md"

SAMPLE_RATE = 44100
QUALITY = 3  # libvorbis -q:a, about 112 kbit/s for stereo
MUSIC_LUFS = -18.0  # integrated loudness target of music
EFFECT_LUFS = -16.0  # integrated loudness target of sound effects
TRUE_PEAK = -1.5  # dBTP ceiling of loudnorm
KINDS = ("music", "effect")
FIELDS = ("source", "target", "kind", "event", "title", "author", "url", "license")
PLACEHOLDER = "TBD"  # accepted for author and url until the source page is known; flagged in the credits
FADE_IN = 0.03  # seconds of fade in at the start of a cut
FADE_OUT = 0.25  # seconds of fade out at the end of a cut


def find_tool(name):
    for candidate in (shutil.which(name), f"/opt/homebrew/bin/{name}", f"/usr/local/bin/{name}"):
        if candidate and Path(candidate).exists():
            return candidate
    return None


def encoder():
    """(ffmpeg, oggenc or None): oggenc is only used when ffmpeg has no libvorbis encoder."""
    ff = find_tool("ffmpeg")
    if not ff:
        sys.exit("ffmpeg not found: install it (e.g. brew install ffmpeg)")
    encoders = subprocess.run([ff, "-hide_banner", "-encoders"], capture_output=True, text=True).stdout
    if "libvorbis" in encoders:
        return ff, None
    oggenc = find_tool("oggenc")
    if not oggenc:
        sys.exit("this ffmpeg has no libvorbis encoder and oggenc is missing: brew install vorbis-tools")
    return ff, oggenc


def load_manifest():
    entries = json.loads(MANIFEST.read_text(encoding="utf-8"))["sounds"]
    for extra in sorted(MANIFEST.parent.glob("*.json")):  # AUD2: one more file per feature (village.json)
        if extra != MANIFEST:
            entries += json.loads(extra.read_text(encoding="utf-8"))["sounds"]
    targets = set()
    for e in entries:
        missing = [f for f in FIELDS if not e.get(f)]
        if missing:
            sys.exit(f"manifest entry {e} misses {missing}")
        if e["kind"] not in KINDS:
            sys.exit(f"manifest entry {e['target']}: kind must be one of {KINDS}")
        if not e["target"].endswith(".ogg") or e["target"] != e["target"].lower():
            sys.exit(f"manifest entry {e['target']}: target must be a lower-case .ogg path")
        if e["target"] in targets:
            sys.exit(f"manifest lists {e['target']} twice")
        targets.add(e["target"])
        if ("start" in e) != ("duration" in e):
            sys.exit(f"manifest entry {e['target']}: start and duration go together")
        if "start" in e and not (float(e["start"]) >= 0 and float(e["duration"]) > FADE_IN + FADE_OUT):
            sys.exit(f"manifest entry {e['target']}: start must be >= 0 and duration > {FADE_IN + FADE_OUT}")
        if "loop" in e and not ("start" in e and 0 < float(e["loop"]) < float(e["duration"]) / 2):
            sys.exit(f"manifest entry {e['target']}: loop needs start and duration and must lie between 0 and duration / 2")
        if e.get("pending") and not e.get("search"):
            sys.exit(f"manifest entry {e['target']}: a pending entry needs the search to recommend")
        if e.get("pending"):
            continue
        for f in ("author", "url"):
            if e[f] == PLACEHOLDER:
                print(f"warning  {e['target']}: {f} is still {PLACEHOLDER}")
    return entries


def convert(ff, oggenc, entry, raw_dir, force):
    src = raw_dir / entry["source"]
    dst = SOUNDS / entry["target"]
    if not src.exists():
        if entry.get("pending") and not dst.exists():
            print(f"pending  {entry['target']} (download: {entry['search']})")
            return
        if dst.exists():
            print(f"keep     {entry['target']} (source {src.name} not in {raw_dir})")
            return
        sys.exit(f"missing source {src} for {entry['target']}")
    if dst.exists() and not force and dst.stat().st_mtime >= src.stat().st_mtime:
        print(f"skip     {entry['target']} (up to date)")
        return
    music = entry["kind"] == "music"
    lufs = float(entry.get("lufs", MUSIC_LUFS if music else EFFECT_LUFS))
    peak = float(entry.get("true_peak", TRUE_PEAK))
    filters = f"loudnorm=I={lufs}:TP={peak}:LRA=11"
    cut = []
    if "loop" in entry:
        convert_loop(ff, oggenc, entry, src, dst, lufs, peak, music)
        return
    if "start" in entry:
        start, duration = float(entry["start"]), float(entry["duration"])
        cut = ["-ss", f"{start:.3f}", "-t", f"{duration:.3f}"]
        filters = f"afade=t=in:d={FADE_IN},afade=t=out:st={duration - FADE_OUT:.3f}:d={FADE_OUT}," + filters
    decode = [ff, "-hide_banner", "-loglevel", "error", "-y", *cut, "-i", str(src), "-vn", "-map_metadata", "-1",
              "-af", filters,
              "-ar", str(SAMPLE_RATE), "-ac", "2" if music else "1"]
    encode(oggenc, decode, src, dst)
    print(f"convert  {entry['target']} ({dst.stat().st_size // 1024} KiB)")


def encode(oggenc, decode, src, dst):
    """Runs the ffmpeg command decode (input, filters, rate and channels set) and writes dst as Ogg Vorbis."""
    dst.parent.mkdir(parents=True, exist_ok=True)
    if oggenc is None:
        subprocess.run(decode + ["-c:a", "libvorbis", "-q:a", str(QUALITY), str(dst)], check=True)
    else:  # ffmpeg decodes and normalises to WAV on a pipe, oggenc encodes
        wav = subprocess.Popen(decode + ["-bitexact", "-f", "wav", "-c:a", "pcm_s16le", "-"], stdout=subprocess.PIPE)
        subprocess.run([oggenc, "--quiet", "--ignorelength", "-q", str(QUALITY), "-o", str(dst), "-"],
                       stdin=wav.stdout, check=True)
        wav.stdout.close()
        if wav.wait() != 0:
            sys.exit(f"ffmpeg failed on {src}")


def loop_graph(start, duration, loop):
    """The filter graph of a seamless loop: the tail after duration crossfaded (equal power) into the head."""
    return (f"[0:a]atrim=start={start:.3f}:end={start + duration + loop:.3f},asetpts=PTS-STARTPTS,asplit=2[a][b];"
            f"[a]atrim=end={duration:.3f},asetpts=PTS-STARTPTS,afade=t=in:d={loop:.3f}:curve=qsin[head];"
            f"[b]atrim=start={duration:.3f},asetpts=PTS-STARTPTS,afade=t=out:d={loop:.3f}:curve=qsin[tail];"
            f"[head][tail]amix=inputs=2:duration=first:normalize=0")


def convert_loop(ff, oggenc, entry, src, dst, lufs, peak, music):
    start, duration, loop = float(entry["start"]), float(entry["duration"]), float(entry["loop"])
    graph = loop_graph(start, duration, loop)
    if entry.get("compress"):  # acompressor options: tames the crest of a peaky bed so it can reach its loudness
        graph += f",acompressor={entry['compress']}"
    if entry.get("limit") is not None and not music:  # measure the mono mix that is shipped, not the stereo source
        graph += ",pan=mono|c0=0.5*c0+0.5*c1"
    norm = f"loudnorm=I={lufs}:TP={peak}:LRA=11"
    limit = entry.get("limit")  # dBFS: a final brick-wall limiter so a peaky loop can still reach its loudness target
    probe = subprocess.run([ff, "-hide_banner", "-nostats", "-i", str(src), "-vn", "-filter_complex",
                            f"{graph},{norm}:print_format=json", "-f", "null", "-"],
                           capture_output=True, text=True, check=True).stderr
    measured = json.loads(probe[probe.rindex("{"):probe.rindex("}") + 1])
    linear = (f"{norm}:linear=true:measured_I={measured['input_i']}:measured_TP={measured['input_tp']}"
              f":measured_LRA={measured['input_lra']}:measured_thresh={measured['input_thresh']}"
              f":offset={measured['target_offset']}")
    if limit is not None:  # a plain gain to the target, the limiter takes the peaks above the ceiling
        gain = lufs - float(measured["input_i"])
        linear = f"volume={gain:.2f}dB,alimiter=limit={10 ** (float(limit) / 20):.4f}:level=disabled"
    decode = [ff, "-hide_banner", "-loglevel", "error", "-y", "-i", str(src), "-vn", "-map_metadata", "-1",
              "-filter_complex", f"{graph},{linear}", "-ar", str(SAMPLE_RATE), "-ac", "2" if music else "1"]
    encode(oggenc, decode, src, dst)
    print(f"convert  {entry['target']} (loop of {duration:g} s, {dst.stat().st_size // 1024} KiB)")


def row(e):
    link = PLACEHOLDER if e["url"] == PLACEHOLDER else f"[link]({e['url']})"
    return f"| {e['title']} | {e['author']} | {link} | `assets/pirates_n_ships/sounds/{e['target']}` |"


def write_credits(entries):
    lines = [
        "# Credits",
        "",
        "<!-- Generated by tools/convert_sounds.py from tools/sounds/manifest.json. Do not edit by hand. -->",
        "",
        "The music and sound effects below come from Pixabay and are used under the Pixabay Content License "
        "(free use and modification, no attribution required, no redistribution of the files on their own). "
        "We credit the authors anyway. The files were converted to Ogg Vorbis and loudness-normalised.",
        "",
    ]
    pending_downloads = [e for e in entries if e.get("pending") and not (SOUNDS / e["target"]).exists()]
    entries = [e for e in entries if e not in pending_downloads]
    for kind, heading in (("music", "Music"), ("effect", "Sound effects")):
        rows = [row(e) for e in entries if e["kind"] == kind]
        if not rows:
            continue
        lines += [f"## {heading}", "", "| Title | Author | Source | File in the mod |", "|---|---|---|---|", *rows, ""]
        collections = []
        for e in entries:
            c = e.get("collection")
            if e["kind"] == kind and c and (e["author"], c) not in collections:
                collections.append((e["author"], c))
        if collections:
            lines += ["Collections: " + ", ".join(f"[{author}]({c})" for author, c in collections), ""]
        pending = [e["target"] for e in entries if e["kind"] == kind and PLACEHOLDER in (e["author"], e["url"])]
        if pending:
            lines += [f"**Warning:** author or source page still {PLACEHOLDER} for "
                      + ", ".join(f"`{t}`" for t in pending) + ".", ""]
    if pending_downloads:
        lines += ["## Still to download", "",
                  "The mod already plays these sounds but has no file for them yet, so they stay silent. "
                  "Recommended search on Pixabay:", "",
                  "| File in the mod | What | Search |", "|---|---|---|",
                  *[f"| `assets/pirates_n_ships/sounds/{e['target']}` | {e['title']} | {e['search']} |"
                    for e in pending_downloads], ""]
    CREDITS.write_text("\n".join(lines), encoding="utf-8")
    print(f"wrote    {CREDITS.relative_to(ROOT)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("raw_dir", nargs="?", default=str(ROOT / "raw_sound"), help="folder with the source files")
    parser.add_argument("--only", help="convert only the entries whose target contains this text")
    parser.add_argument("--force", action="store_true", help="convert even when the target is up to date")
    args = parser.parse_args()
    entries = load_manifest()
    ff, oggenc = encoder()
    raw_dir = Path(args.raw_dir).resolve()
    for e in entries:
        if args.only is None or args.only in e["target"]:
            convert(ff, oggenc, e, raw_dir, args.force)
    write_credits(entries)


if __name__ == "__main__":
    main()
