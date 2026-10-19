#!/usr/bin/env python3
"""Checks the release texts against the code (docs/releasing.md, "Cutting a release").

Usage:
    check_release_texts.py [file ...]   check the given Markdown files (default: the store page, the README,
                                        docs/features.md and the notes of the version being released, see below)
    check_release_texts.py --self-test  check the rules on fixed input

What fails, per file and line:
- a registry id `pirates_n_ships:<path>` that is no item, block, entity or effect in the generated lang
  (common/src/generated/resources/assets/pirates_n_ships/lang/en_us.json);
- a config key in backticks whose first part is one of our config sections (`almanac.give_on_first_join`) and that
  has no `pirates_n_ships.configuration.<key>` entry in that lang;
- an in-game name in italics (`*Sail Winch*`, `_Bilge Pumps_`): in these texts italics are reserved for the names of
  our items, blocks, mobs and effects, so every italic span must be one of their English names (case-insensitive, a
  plural "s" or "es" allowed) or the noun of a wood family (`*Helm*` stands for the Oak Helm, the Spruce Helm, ...;
  WOOD1); write emphasis in bold instead;
- a dependency named with a version (`Sable 2.0.6`, `GeckoLib: 4.9.3`, `| JEI | 19.39.0.372 |`) whose version is not
  the one in gradle.properties (a Maven suffix such as `+mc.1.21.1` may be left out);
- in a release-notes file (`*-notes.md`), a dependency of the release that is not named with its version at all;
- an image link (`![alt](url)`) in any checked file that is not an absolute raw URL on `main` under
  docs/release/images/ (IMAGE_BASE) or whose PNG is not in docs/release/images/ (REL2).

The pasted part of the store page (everything after the line "PASTE FROM HERE") is also held to the voice rules of
its maintainer notes (REL2, the human, 2026-10-19: short, a scene per section, nothing that reads machine-written):
- at most WORD_BUDGET words (image links, link targets and Markdown marks do not count);
- no bullet or numbered list longer than three items;
- every `##` section, and the hook above the first one, opens with the player doing something: its first word is
  "You"/"Your" or an imperative from OPENING_VERBS;
- none of the BANNED phrases (case-insensitive: "immersive", "seamless", "robust", "experience", "dive into", ...),
  no question mark (rhetorical questions), no em-dash, no adjective triplet ("fast, fun and deep": three bare
  lowercase words joined by commas and "and"/"or").
That part and the README's top (above its first `##` heading) must not carry internal names (INTERNAL: work-package
ids such as MOB5 or STR10b, "GameTest", "playtest", "agent", "package", "TODO").

The version being released is the environment variable VERSION when set (the release workflow's "Release notes"
step sets it to the tag without its `v`, e.g. 0.1.0 for v0.1.0), otherwise `mod_version` from gradle.properties. Its
notes are docs/release/<version>-notes.md, the file the workflow publishes; they are checked when they exist (a
hand-written notes file is optional after the first release) and the summary says when there are none.

The output is one line per problem and a summary; the exit code is 1 when anything failed.
"""
import json
import os
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANG = ROOT / "common/src/generated/resources/assets/pirates_n_ships/lang/en_us.json"
GRADLE_PROPERTIES = ROOT / "gradle.properties"
DEFAULT_FILES = ["docs/release/store-page.md", "README.md", "docs/features.md"]
STORE_PAGE = "store-page.md"
PASTE_MARKER = "PASTE FROM HERE"
IMAGES = ROOT / "docs/release/images"
IMAGE_BASE = "https://raw.githubusercontent.com/Richard-Sen27/pirates-n-ships/main/docs/release/images/"
IMAGE_LINK = re.compile(r"!\[[^\]]*\]\(([^)\s]+)\)")
LINK = re.compile(r"\[([^\]]*)\]\([^)\s]+\)")
WORD_BUDGET = 450
MAX_LIST_ITEMS = 3
LIST_ITEM = re.compile(r"^\s*(?:[-*+]|\d+\.)\s+")
# First words that put the player to work (REL2). Add a verb when a new section needs one.
OPENING_VERBS = {
    "you", "your", "build", "lay", "set", "sail", "turn", "take", "hire", "blow", "run", "follow", "open", "install",
    "put", "load", "fire", "hold", "trim", "steer", "raise", "pump", "nail", "throw", "cross", "find", "read",
    "press", "haul", "drop", "sign", "dig", "chart", "trade", "fly", "launch", "fight", "board", "row", "climb",
}
BANNED = [
    (re.compile(r"\bimmersive\b", re.I), "immersive"),
    (re.compile(r"\bseamless(?:ly)?\b", re.I), "seamless"),
    (re.compile(r"\brobust\b", re.I), "robust"),
    (re.compile(r"\bcomprehensive\b", re.I), "comprehensive"),
    (re.compile(r"\bexperiences?\b", re.I), "experience"),
    (re.compile(r"\bwhether you(?:'re|’re| are)\b", re.I), "whether you're"),
    (re.compile(r"\blook no further\b", re.I), "look no further"),
    (re.compile(r"\bdive into\b", re.I), "dive into"),
    (re.compile(r"\belevates?\b", re.I), "elevate"),
    (re.compile(r"\bunleash(?:es)?\b", re.I), "unleash"),
    (re.compile(r"\bwelcome to\b", re.I), "welcome to"),
    (re.compile(r"\bin this mod\b", re.I), "in this mod"),
    (re.compile("—"), "an em-dash"),
    (re.compile(r"\?"), "a question mark (rhetorical question)"),
]
TRIPLET = re.compile(r"(?<![\w'])([a-z]+), ([a-z]+),? (?:and|or) ([a-z]+)\b")
INTERNAL = re.compile(r"\b(?:[A-Z]{1,5}\d+[a-z]?|GameTests?|playtests?|agents?|packages?|TODO)\b", re.I)
INTERNAL_ID = re.compile(r"^[A-Z]{1,5}\d+[a-z]?$")
NOTES = "docs/release/{version}-notes.md"
MOD_ID = "pirates_n_ships"

# Dependency names as players read them -> the gradle.properties key that holds the version. Longer names first, so
# "Fabric API" is never read as plain "Fabric".
DEPENDENCIES = [
    ("Forge Config API Port", "forgeconfigapiport_version"),
    ("Player Animation Library", "pal_version"),
    ("Fabric Loader", "fabric_loader_version"),
    ("Fabric API", "fabric_version"),
    ("Minecraft", "minecraft_version"),
    ("NeoForge", "neoforge_version"),
    ("GeckoLib", "geckolib_version"),
    ("Flywheel", "flywheel_version"),
    ("Ponder", "ponder_version"),
    ("Sable", "sable_version"),
    ("JEI", "jei_version"),
    ("Java", "java_version"),
]
# Gap allowed between a dependency's name and its version: spaces, table bars, colons, backticks, bold marks, "version".
VERSION_AFTER = r"(?:[\s|:`*]|version|v(?=\d))*(\d+(?:\.\d+)*(?:\+[0-9A-Za-z.]+)?)"
REGISTRY_ID = re.compile(MOD_ID + r":([a-z0-9_/.]+)")
BACKTICK = re.compile(r"`([^`\n]+)`")
CONFIG_KEY = re.compile(r"^[a-z0-9_]+(?:\.[a-z0-9_]+)+$")
FILE_NAME = re.compile(r"\.(?:png|md|json|toml|py|java|jar|nbt|ogg|bbmodel|gradle|yml|txt)$")
# *Name* or _Name_, not **bold**, not inside a word (snake_case) and not a list bullet.
ITALIC = re.compile(r"(?<![*\w])\*(?!\*)([^*\n]+?)(?<!\s)\*(?!\*)|(?<![_\w])_(?!_)([^_\n]+?)(?<!\s)_(?![_\w])")


def load_lang(path=LANG):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def release_version(props, environ=os.environ):
    """The version whose notes are checked: VERSION from the release workflow, else gradle.properties' mod_version."""
    return environ.get("VERSION") or props.get("mod_version", "")


def default_files(props, environ=os.environ, root=ROOT):
    """The store page, the README and, when it exists, the notes file the workflow publishes for this version."""
    notes = NOTES.format(version=release_version(props, environ))
    return DEFAULT_FILES + [notes] if (root / notes).exists() else list(DEFAULT_FILES)


def load_properties(path=GRADLE_PROPERTIES):
    props = {}
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip()
    return props


class Facts:
    """What the texts are checked against, taken from the lang file and gradle.properties."""

    def __init__(self, lang, props):
        prefix = re.compile(r"^(item|block|entity|effect)\." + MOD_ID + r"\.([a-z0-9_/.]+)$")
        self.registry_ids = set()
        self.names = set()
        for key, value in lang.items():
            match = prefix.match(key)
            if match:
                self.registry_ids.add(match[2])
                self.names.add(value.casefold())
        config_prefix = MOD_ID + ".configuration."
        self.config_keys = {k[len(config_prefix):] for k in lang if k.startswith(config_prefix)
                            and not k.endswith(".tooltip")}
        self.config_sections = {k for k in self.config_keys if "." not in k}
        self.family_nouns = family_nouns(self.names)
        self.props = props
        self.images = IMAGES

    def is_name(self, text):
        text = text.strip().casefold()
        text = re.sub(r"^(the|a|an) ", "", text)
        candidates = {text, text.removesuffix("s"), text.removesuffix("es")}
        return any(c in self.names or c in self.family_nouns for c in candidates)


FAMILY_MIN_WOODS = 5


def family_nouns(names):
    """The nouns of the wood families (WOOD1): "helm" is a name when "oak helm", "spruce helm", ... exist. A suffix
    after a space counts when at least FAMILY_MIN_WOODS distinct prefixes carry it, so a one-off like "jolly roger
    flag" does not make "flag" a name."""
    prefixes = {}
    for name in names:
        words = name.split(" ")
        for cut in range(1, len(words)):
            prefixes.setdefault(" ".join(words[cut:]), set()).add(" ".join(words[:cut]))
    return {noun for noun, heads in prefixes.items() if len(heads) >= FAMILY_MIN_WOODS}


def check_text(name, text, facts):
    """Problems found in one file, as "name:line: message" strings."""
    problems = []
    is_notes = name.endswith("-notes.md")
    seen_dependencies = set()
    for number, line in enumerate(text.splitlines(), 1):
        where = f"{name}:{number}"
        for match in REGISTRY_ID.finditer(line):
            path = match[1].rstrip(".")
            if path not in facts.registry_ids:
                problems.append(f"{where}: {MOD_ID}:{path} is no item, block, entity or effect in the generated lang")
        for match in BACKTICK.finditer(line):
            token = match[1].strip()
            if CONFIG_KEY.match(token) and not FILE_NAME.search(token) \
                    and token.split(".")[0] in facts.config_sections \
                    and token not in facts.config_keys:
                problems.append(f"{where}: config key `{token}` does not exist (no {MOD_ID}.configuration.{token})")
        for match in ITALIC.finditer(BACKTICK.sub(" ", line)):
            span = match[1] or match[2]
            if not facts.is_name(span):
                problems.append(f"{where}: *{span}* is in italics but is no item, block, mob or effect name "
                                f"(italics are for in-game names; use bold for emphasis)")
        rest = line
        for dependency, key in DEPENDENCIES:
            pattern = re.compile(r"(?<![\w-])" + re.escape(dependency) + r"(?![\w-])" + VERSION_AFTER)
            for match in pattern.finditer(rest):
                seen_dependencies.add(dependency)
                stated, expected = match[1], facts.props.get(key, "")
                if stated not in {expected, expected.split("+")[0]}:
                    problems.append(f"{where}: {dependency} {stated} differs from gradle.properties "
                                    f"{key}={expected}")
            # Blank out what this dependency matched so a shorter name ("Fabric" in "Fabric API") cannot re-match it.
            rest = re.sub(r"(?<![\w-])" + re.escape(dependency) + r"(?![\w-])", " " * len(dependency), rest)
    for number, line in enumerate(text.splitlines(), 1):
        for match in IMAGE_LINK.finditer(BACKTICK.sub(" ", line)):
            url = match[1]
            if not url.startswith(IMAGE_BASE):
                problems.append(f"{name}:{number}: image {url} is no absolute raw URL under {IMAGE_BASE}")
            elif not (facts.images / url[len(IMAGE_BASE):]).is_file():
                problems.append(f"{name}:{number}: image {url[len(IMAGE_BASE):]} is not in docs/release/images/")
    if name.endswith(STORE_PAGE):
        lines = text.splitlines()
        start = next((i + 1 for i, line in enumerate(lines) if line.strip() == PASTE_MARKER), None)
        if start is None:
            problems.append(f"{name}: no line \"{PASTE_MARKER}\" marks the pasted part")
        else:
            problems += check_voice(name, lines[start:], start)
    if name.endswith("README.md"):
        lines = text.splitlines()
        end = next((i for i, line in enumerate(lines) if i > 0 and line.startswith("## ")), len(lines))
        problems += check_internal(name, lines[:end], 0)
    if is_notes:
        for dependency, _ in DEPENDENCIES:
            if dependency not in seen_dependencies:
                problems.append(f"{name}: the release notes do not name {dependency} with its version")
    return problems


def prose(line):
    """A line as read: images dropped, links reduced to their text, inline code and Markdown marks removed."""
    line = IMAGE_LINK.sub(" ", line)
    line = LINK.sub(lambda m: m[1], line)
    line = BACKTICK.sub(" ", line)
    line = LIST_ITEM.sub("", line)
    return re.sub(r"[#*_>]|^-{3,}$", " ", line)


def count_words(lines):
    return sum(len(re.findall(r"[A-Za-z0-9][\w'’.-]*", prose(line))) for line in lines)


def check_internal(name, lines, offset):
    """Internal names (package ids, "GameTest", "playtest", ...) on a page players read."""
    problems = []
    for number, line in enumerate(lines, offset + 1):
        for match in INTERNAL.finditer(prose(line)):
            word = match[0]
            if word[0].isalpha() and (INTERNAL_ID.match(word) or not re.search(r"\d", word)):
                problems.append(f"{name}:{number}: internal name \"{word}\" on a page players read")
    return problems


def check_voice(name, lines, offset):
    """The store page's voice rules (REL2) on its pasted part; `offset` is the line number before `lines`."""
    problems = []
    words = count_words(lines)
    if words > WORD_BUDGET:
        problems.append(f"{name}: the pasted part has {words} words, over the budget of {WORD_BUDGET}")
    run, run_start = 0, 0
    for number, line in enumerate(lines + ["end"], offset + 1):
        if LIST_ITEM.match(line):
            if run == 0:
                run_start = number
            run += 1
        elif line.strip() and not line.startswith((" ", "\t")):
            if run > MAX_LIST_ITEMS:
                problems.append(f"{name}:{run_start}: a list of {run} items (at most {MAX_LIST_ITEMS}; "
                                f"write a scene instead)")
            run = 0
    for number, line in enumerate(lines, offset + 1):
        text = prose(line)
        for pattern, label in BANNED:
            if pattern.search(text):
                problems.append(f"{name}:{number}: {label} reads as machine-written")
        for match in TRIPLET.finditer(text):
            problems.append(f"{name}:{number}: adjective triplet \"{match[0]}\"; show one thing instead")
    problems += check_internal(name, lines, offset)
    # Each section (and the hook above the first) opens with the player doing something.
    heading, opened = "the hook", False
    for number, line in enumerate(lines, offset + 1):
        if line.startswith("## "):
            heading, opened = line[3:].strip(), False
            continue
        text = prose(line).strip()
        if opened or not text:
            continue
        opened = True
        first = re.match(r"[A-Za-z']+", text)
        if not first or first[0].casefold() not in OPENING_VERBS:
            problems.append(f"{name}:{number}: \"{heading}\" opens with \"{text.split()[0]}\"; open with the player "
                            f"doing something (You, Your or a verb from OPENING_VERBS)")
    return problems


def self_test():
    lang = {
        "item.pirates_n_ships.sail_winch": "Sail Winch",
        "block.pirates_n_ships.bilge_pump": "Bilge Pump",
        "entity.pirates_n_ships.kraken": "Kraken",
        **{f"block.pirates_n_ships.{w}_helm": f"{w.replace('_', ' ').title()} Helm"
           for w in ("oak", "spruce", "birch", "jungle", "dark_oak")},
        "item.pirates_n_ships.jolly_roger_flag": "Jolly Roger Flag",
        "pirates_n_ships.configuration.almanac": "Almanac",
        "pirates_n_ships.configuration.almanac.give_on_first_join": "Gift",
        "pirates_n_ships.configuration.almanac.give_on_first_join.tooltip": "…",
    }
    props = {key: "1.0.0" for _, key in DEPENDENCIES}
    props.update(sable_version="2.0.6", pal_version="1.1.6+mc.1.21.1", fabric_version="0.116.12+1.21.1",
                 minecraft_version="1.21.1", java_version="21")
    facts = Facts(lang, props)
    good = ("Use the *Sail Winch* and two *Bilge Pumps*; beware the _Kraken_. A *Helm* or two *Helms*, a *Dark Oak Helm*.\n"
            "`pirates_n_ships:sail_winch`, `almanac.give_on_first_join`, `en_us.json`, `/pirates wind set`.\n"
            "Sable 2.0.6 | Player Animation Library | 1.1.6 | Fabric API 0.116.12+1.21.1, Minecraft 1.21.1, Java 21\n"
            "snake_case_word and **bold** and a * bullet, `boarding.png`, `net.foo.*` or `net.bar.*`.\n")
    assert check_text("store.md", good, facts) == [], check_text("store.md", good, facts)
    bad = ("A *Sea Serpent* and `pirates_n_ships:sea_serpent` and `almanac.give_on_join`; an *Oak* and a *Flag*.\n"
           "Sable 2.0.5, Fabric API 0.115.0, GeckoLib: 4.9.2\n")
    problems = check_text("store.md", bad, facts)
    expected = ["sea_serpent is no item", "*Sea Serpent* is in italics", "*Oak* is in italics", "*Flag* is in italics",
                "`almanac.give_on_join` does not exist",
                "Sable 2.0.5 differs", "Fabric API 0.115.0 differs", "GeckoLib 4.9.2 differs"]
    for fragment in expected:
        assert any(fragment in p for p in problems), f"missed {fragment!r}: {problems}"
    assert len(problems) == len(expected), problems
    notes = check_text("0.1.0-notes.md", "Sable 2.0.6 only\n", facts)
    assert any("do not name GeckoLib" in p for p in notes) and not any("name Sable" in p for p in notes), notes
    # REL2: images, the store page's voice and internal names.
    with tempfile.TemporaryDirectory() as tmp:
        facts.images = Path(tmp)
        (facts.images / "hero.png").write_bytes(b"png")
        img = ("![a](" + IMAGE_BASE + "hero.png) ![b](" + IMAGE_BASE + "gone.png) ![c](docs/release/images/hero.png)"
               " `![in code](https://example.org/x.png)`\n")
        problems = check_text("README.md", img, facts)
        assert len(problems) == 2 and "gone.png is not in" in problems[0] and "no absolute raw URL" in problems[1], \
            problems
        page = ("Notes may say anything: a list\n- 1\n- 2\n- 3\n- 4\nand GameTest.\n" + PASTE_MARKER + "\n---\n"
                "![x](" + IMAGE_BASE + "hero.png)\n\nYou lay a keel and set a *Helm*.\n\n## Sail her\n\n"
                "Turn her bow off the wind, then the sail, the wheel and the swell.\n\n## Get aboard\n\n"
                "1. Install it.\n2. Open the book.\n3. Sail.\n\n**Needs:** [Sable](https://modrinth.com/mod/sable).\n")
        assert check_text("docs/release/store-page.md", page, facts) == [], \
            check_text("docs/release/store-page.md", page, facts)
        bad_page = (PASTE_MARKER + "\nThis immersive mod will elevate your experience — seamlessly.\n\n"
                    "## Sail her\n\nWhether you're new, look no further: dive into the sea. Ready to sail?\n"
                    "It is fast, fun and deep. Unleash it, welcome to the fleet, in this mod (STR10b, a playtest).\n"
                    "\n## Lists\n\nYou read:\n- a\n- b\n  more of b\n- c\n- d\n")
        problems = check_text("docs/release/store-page.md", bad_page, facts)
        for fragment in ["immersive", "elevate", "experience", "em-dash", "seamless", "whether you're",
                         "look no further", "dive into", "question mark", "adjective triplet", "unleash", "welcome to",
                         "in this mod", "\"STR10b\"", "\"playtest\"", "\"the hook\" opens with \"This\"",
                         "\"Sail her\" opens with \"Whether\"", "a list of 4 items"]:
            assert any(fragment in p for p in problems), f"missed {fragment!r}: {problems}"
        long_page = PASTE_MARKER + "\nYou sail. " + "word " * WORD_BUDGET + "\n"
        assert any("over the budget" in p for p in check_text("docs/release/store-page.md", long_page, facts))
        assert count_words(["![x](https://a/b.png) You [read it](https://c/d) **now**, 1.21.1."]) == 5
        readme = "# Title\n\nYou sail (MOB5) on 1.21.1.\n\n## Developers\n\nThe package and GameTests.\n"
        problems = check_text("README.md", readme, facts)
        assert len(problems) == 1 and "\"MOB5\"" in problems[0], problems
        assert any("no line" in p for p in check_text("docs/release/store-page.md", "You sail.\n", facts))
    facts.images = IMAGES
    assert release_version({"mod_version": "0.1.0"}, {}) == "0.1.0"
    assert release_version({"mod_version": "0.1.0"}, {"VERSION": "0.2.0-beta.1"}) == "0.2.0-beta.1"
    assert NOTES.format(version="0.1.0") == "docs/release/0.1.0-notes.md"
    print("check_release_texts self-test passed")


def main(argv):
    if "--self-test" in argv:
        self_test()
        return 0
    unknown = [a for a in argv if a.startswith("--")]
    if unknown:
        sys.exit(f"unknown option(s): {' '.join(unknown)}\n{__doc__}")
    props = load_properties()
    files = argv or default_files(props)
    if not argv and len(files) == len(DEFAULT_FILES):
        print(f"no release notes for {release_version(props)} ({NOTES.format(version=release_version(props))})")
    facts = Facts(load_lang(), props)
    problems = []
    for name in files:
        path = Path(name) if Path(name).is_absolute() else ROOT / name
        if not path.exists():
            problems.append(f"{name}: file not found")
            continue
        problems += check_text(name, path.read_text(encoding="utf-8"), facts)
    for problem in problems:
        print(problem)
    print(f"{len(files)} file(s) ({', '.join(files)}) checked against {len(facts.registry_ids)} registry ids, "
          f"{len(facts.config_keys)} config keys and gradle.properties: "
          + (f"{len(problems)} problem(s)" if problems else "all good"))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
