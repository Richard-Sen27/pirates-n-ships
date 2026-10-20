"""Converts the source sounds listed in tools/sounds/*.json to Ogg Vorbis and writes docs/credits.md.

Usage (from the repository root, needs ffmpeg on the PATH or in /opt/homebrew/bin; when that ffmpeg is built
without libvorbis, as Homebrew's ffmpeg 8 is, oggenc from vorbis-tools encodes instead: brew install vorbis-tools):

    python3 tools/convert_sounds.py [RAW_DIR] [--force]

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

Optional loop field (AUD2), with start and duration: a seamless loop of duration seconds. The converter reads
loop seconds more than duration, crossfades that extra tail into the head (equal power) and normalises the loudness in
two passes with one fixed gain (no fade in or out, no level step at the seam).

Optional pending field (AUD2): true for a sound whose source file the human has not downloaded yet. While neither the
source nor the target exists the entry is skipped (printed as pending) and left out of the credits; the moment the
converted file exists it is credited like any other. Datagen lists only the variants whose .ogg exists, so the event
stays registered and silent until then.

The manifest is every tools/sounds/*.json file (each {"sounds": [...]}), read in name order: manifest.json holds the
original table, other files one feature's sounds each (village.json: the coast, the tavern and the villagers' voices).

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
MANIFESTS = ROOT / "tools" / "sounds"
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
    entries = []
    for manifest in sorted(MANIFESTS.glob("*.json")):
        entries += json.loads(manifest.read_text(encoding="utf-8"))["sounds"]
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
        if "loop" in e and not ("start" in e and 0 < float(e["loop"]) < float(e["duration"])):
            sys.exit(f"manifest entry {e['target']}: loop needs start and duration, and 0 < loop < duration")
        for f in ("author", "url"):
            if e[f] == PLACEHOLDER and credited(e):
                print(f"warning  {e['target']}: {f} is still {PLACEHOLDER}")
    return entries


def convert(ff, oggenc, entry, raw_dir, force):
    src = raw_dir / entry["source"]
    dst = SOUNDS / entry["target"]
    if not src.exists():
        if entry.get("pending") and not dst.exists():
            print(f"pending  {entry['target']} (drop {entry['source']} into {raw_dir})")
            return
        if dst.exists():
            print(f"keep     {entry['target']} (source {src.name} not in {raw_dir})")
            return
        sys.exit(f"missing source {src} for {entry['target']}")
    if dst.exists() and not force and dst.stat().st_mtime >= src.stat().st_mtime:
        print(f"skip     {entry['target']} (up to date)")
        return
    music = entry["kind"] == "music"
    lufs = MUSIC_LUFS if music else EFFECT_LUFS
    filters = f"loudnorm=I={lufs}:TP={TRUE_PEAK}:LRA=11"
    cut = []
    if "loop" in entry:
        loop_convert(ff, oggenc, entry, src, dst, lufs)
        return
    if "start" in entry:
        start, duration = float(entry["start"]), float(entry["duration"])
        cut = ["-ss", f"{start:.3f}", "-t", f"{duration:.3f}"]
        filters = f"afade=t=in:d={FADE_IN},afade=t=out:st={duration - FADE_OUT:.3f}:d={FADE_OUT}," + filters
    decode = [ff, "-hide_banner", "-loglevel", "error", "-y", *cut, "-i", str(src), "-vn", "-map_metadata", "-1",
              "-af", filters,
              "-ar", str(SAMPLE_RATE), "-ac", "2" if music else "1"]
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
    print(f"convert  {entry['target']} ({dst.stat().st_size // 1024} KiB)")


def loudnorm_measure(ff, cmd_in, graph, lufs):
    """First loudnorm pass over the filter graph's output: the measured values for the linear second pass."""
    out = subprocess.run([ff, "-hide_banner", "-nostats", *cmd_in, "-filter_complex",
                          graph + f",loudnorm=I={lufs}:TP={TRUE_PEAK}:LRA=11:print_format=json[out]",
                          "-map", "[out]", "-f", "null", "-"], capture_output=True, text=True, check=True).stderr
    m = json.loads(out[out.rindex("{"):out.rindex("}") + 1])
    return (f"loudnorm=I={lufs}:TP={TRUE_PEAK}:LRA=11:measured_I={m['input_i']}:measured_TP={m['input_tp']}"
            f":measured_LRA={m['input_lra']}:measured_thresh={m['input_thresh']}:offset={m['target_offset']}:linear=true")


def loop_convert(ff, oggenc, entry, src, dst, lufs):
    """A seamless loop: [start + loop, start + duration + loop] with its last loop seconds crossfaded into
    [start, start + loop], so the end runs on into the beginning; one fixed gain (two-pass loudnorm)."""
    start, duration, xf = float(entry["start"]), float(entry["duration"]), float(entry["loop"])
    stereo = entry["kind"] == "music"
    graph = (f"[0:a]aformat=channel_layouts={'stereo' if stereo else 'mono'},"
             f"atrim=start={start:.3f}:end={start + duration + xf:.3f},asetpts=PTS-STARTPTS,asplit=2[a][b];"
             f"[a]atrim=start={xf:.3f},asetpts=PTS-STARTPTS[body];"
             f"[b]atrim=end={xf:.3f},asetpts=PTS-STARTPTS[head];"
             f"[body][head]acrossfade=d={xf:.3f}:c1=qsin:c2=qsin")
    cmd_in = ["-i", str(src)]
    norm = loudnorm_measure(ff, cmd_in, graph, lufs)
    decode = [ff, "-hide_banner", "-loglevel", "error", "-y", *cmd_in, "-filter_complex", f"{graph},{norm}[out]",
              "-map", "[out]", "-map_metadata", "-1", "-ar", str(SAMPLE_RATE), "-ac", "2" if stereo else "1"]
    dst.parent.mkdir(parents=True, exist_ok=True)
    if oggenc is None:
        subprocess.run(decode + ["-c:a", "libvorbis", "-q:a", str(QUALITY), str(dst)], check=True)
    else:
        wav = subprocess.Popen(decode + ["-bitexact", "-f", "wav", "-c:a", "pcm_s16le", "-"], stdout=subprocess.PIPE)
        subprocess.run([oggenc, "--quiet", "--ignorelength", "-q", str(QUALITY), "-o", str(dst), "-"],
                       stdin=wav.stdout, check=True)
        wav.stdout.close()
        if wav.wait() != 0:
            sys.exit(f"ffmpeg failed on {src}")
    print(f"loop     {entry['target']} ({duration:.1f} s, {dst.stat().st_size // 1024} KiB)")


def credited(e):
    """Whether the credits list the entry: always, except a pending sound that was not converted yet."""
    return not e.get("pending") or (SOUNDS / e["target"]).exists()


def row(e):
    link = PLACEHOLDER if e["url"] == PLACEHOLDER else f"[link]({e['url']})"
    return f"| {e['title']} | {e['author']} | {link} | `assets/pirates_n_ships/sounds/{e['target']}` |"


def write_credits(entries):
    lines = [
        "# Credits",
        "",
        "<!-- Generated by tools/convert_sounds.py from tools/sounds/*.json. Do not edit by hand. -->",
        "",
        "The music and sound effects below come from Pixabay and are used under the Pixabay Content License "
        "(free use and modification, no attribution required, no redistribution of the files on their own). "
        "We credit the authors anyway. The files were converted to Ogg Vorbis and loudness-normalised.",
        "",
    ]
    entries = [e for e in entries if credited(e)]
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
    CREDITS.write_text("\n".join(lines), encoding="utf-8")
    print(f"wrote    {CREDITS.relative_to(ROOT)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("raw_dir", nargs="?", default=str(ROOT / "raw_sound"), help="folder with the source files")
    parser.add_argument("--force", action="store_true", help="convert even when the target is up to date")
    args = parser.parse_args()
    entries = load_manifest()
    ff, oggenc = encoder()
    raw_dir = Path(args.raw_dir).resolve()
    for e in entries:
        convert(ff, oggenc, e, raw_dir, args.force)
    write_credits(entries)


if __name__ == "__main__":
    main()
