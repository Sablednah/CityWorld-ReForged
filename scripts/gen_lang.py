#!/usr/bin/env python3
"""Collects the text players read in their own language into assets/cityworld/lang/en_us.json.

The English stays in the Java (Support/Say.java): `Say.tr("City spacing")` makes its key from the text
(`cityworld.say.city_spacing.<hash>`) and sends the English as the fallback. This script finds every such text in
the files listed below and writes key -> English, which is the list a translator works from. Keys written by hand
(the world types, the styles) are kept as they are.

    scripts/gen_lang.py            write en_us.json, and say what each other language file is missing
    scripts/gen_lang.py --check    change nothing; exit 1 if en_us.json is out of date

A text changed in the Java has a new key: the old translation is listed as left behind, to be moved by hand.
A text put together at run time ("up to " + n) has no key: write it `Say.tr("up to %s", n)`. The script lists
the pieces it could not use.
"""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/me/daddychurchill/CityWorld"
LANG = ROOT / "src/main/resources/assets/cityworld/lang"
FILES = ["client/CityWorldCustomizeScreen.java", "client/CityWorldPresetsScreen.java",
         "client/CityWorldStructuresScreen.java"]
# files where only the texts given to Say.tr( are collected (the rest of their strings are not for a player)
CALLS_ONLY = ["CityWorldCommands.java", "Support/SignTools.java"]
# one lower-case word is an id ("off", "auto") unless it is one of these, which a button shows
SHOWN_WORDS = {"none", "nothing"}
# shown through a method the script cannot follow (an enum's name made readable)
EXTRA = ["Normal", "Spooky", "Crystal", "Both", "Cityworld", "Vanilla", "None", "Land", "Cloud", "Lava"]
# the Structures screen's rows for vanilla's own structure sets (StructureChoices.nice of each set's id; another
# mod's sets keep the name their id gives), and the realms its tooltip names
EXTRA += ["Ancient cities", "Buried treasures", "Desert pyramids", "End cities", "Igloos", "Jungle temples",
          "Mineshafts", "Nether complexes", "Nether fossils", "Ocean monuments", "Ocean ruins", "Pillager outposts",
          "Ruined portals", "Shipwrecks", "Strongholds", "Swamp huts", "Trail ruins", "Trial chambers", "Villages",
          "Woodland mansions", "Overworld", "Nether", "End"]


# The game languages that take another's file: Minecraft falls back to English, not to a sister language, so each
# gets a copy. A copy carries COPY_OF; delete that line from one to make it a translation of its own.
VARIANTS = {
    "es_es": ["es_mx", "es_ar", "es_cl", "es_ec", "es_uy", "es_ve"],
    "fr_fr": ["fr_ca"],
    "de_de": ["de_at", "de_ch"],
    "pt_br": ["pt_pt"],
}
COPY_OF = "cityworld.copy_of"


def java_hash(text):
    h = 0
    data = text.encode("utf-16-be")
    for i in range(0, len(data), 2):
        h = (31 * h + ((data[i] << 8) | data[i + 1])) & 0xFFFFFFFF
    return h


def key(english):
    slug, gap = "", False
    for c in english.lower():
        if len(slug) >= 32:
            break
        if "a" <= c <= "z" or "0" <= c <= "9":
            if gap and slug:
                slug += "_"
            slug += c
            gap = False
        else:
            gap = True
    return "cityworld.say.%s.%08x" % (slug, java_hash(english))


ESC = {"n": "\n", "t": "\t", '"': '"', "\\": "\\", "'": "'"}


def tokens(src):
    """Yields ('str', value) for string literals and ('op', text) for everything else worth knowing about."""
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            i = src.index("\n", i) if "\n" in src[i:] else n
        elif src.startswith("/*", i):
            i = src.index("*/", i) + 2
        elif c == '"':
            j, out = i + 1, []
            while src[j] != '"':
                if src[j] == "\\":
                    j += 1
                    if src[j] == "u":
                        out.append(chr(int(src[j + 1:j + 5], 16)))
                        j += 4
                    else:
                        out.append(ESC.get(src[j], src[j]))
                else:
                    out.append(src[j])
                j += 1
            yield ("str", "".join(out))
            i = j + 1
        elif c == "'":
            i = src.index("'", i + 2 if src[i + 1] == "\\" else i + 1) + 1
            yield ("op", "x")
        elif c.isspace():
            i += 1
        elif c.isalnum() or c in "_$.":
            j = i
            while j < n and (src[j].isalnum() or src[j] in "_$."):
                j += 1
            yield ("op", src[i:j])
            i = j
        else:
            yield ("op", c)
            i += 1


def texts(path):
    """Whole string constants ("a" + "b" chains) and, apart, the pieces of strings put together at run time."""
    src = path.read_text(encoding="utf-8")
    src = "\n".join(l for l in src.split("\n") if "LOGGER." not in l)
    toks = list(tokens(src))
    whole, pieces, i = [], [], 0
    while i < len(toks):
        if toks[i][0] != "str":
            i += 1
            continue
        j, value = i, toks[i][1]
        while j + 2 < len(toks) and toks[j + 1] == ("op", "+") and toks[j + 2][0] == "str":
            value += toks[j + 2][1]
            j += 2
        joined_before = i > 0 and toks[i - 1] == ("op", "+")
        joined_after = j + 1 < len(toks) and toks[j + 1] == ("op", "+")
        (pieces if joined_before or joined_after else whole).append(value)
        i = j + 1
    return whole, pieces


def shown(text):
    if not re.search(r"[A-Za-z]", text):
        return False
    if re.fullmatch(r"[a-z0-9_.:/#{}\-]+", text):
        return text in SHOWN_WORDS
    return True


def main():
    check = "--check" in sys.argv
    en_path = LANG / "en_us.json"
    old = json.loads(en_path.read_text(encoding="utf-8"))
    made = {k: v for k, v in old.items() if not k.startswith("cityworld.say.")}
    unused = []
    for name in FILES:
        whole, pieces = texts(JAVA / name)
        for text in whole + EXTRA:
            if shown(text):
                # a language file's value is a pattern: a text with no %s places has its per cent signs doubled
                made.setdefault(key(text), text if "%s" in text else text.replace("%", "%%"))
        unused += [(name, p) for p in pieces if shown(p) and len(p.strip()) > 2]
    for name in CALLS_ONLY:
        src = (JAVA / name).read_text(encoding="utf-8")
        for at in re.finditer(r"(?<![A-Za-z_.])(?:Say\.tr|say)\(", src):
            if re.match(r"(String )?english\b", src[at.end():at.end() + 20]):
                continue  # the file's own helper, which hands its text on
            toks = tokens(src[at.end():at.end() + 2000])
            first = next(toks)
            text = first[1] if first[0] == "str" else None
            for tok in toks:
                if tok == ("op", "+"):
                    nxt = next(toks)
                    if nxt[0] != "str":
                        text = None
                        break
                    text += nxt[1]
                else:
                    break
            if text is None:
                unused.append((name, "(a Say.tr whose text is not one constant)"))
            else:
                made.setdefault(key(text), text if "%s" in text else text.replace("%", "%%"))
    out = json.dumps(made, ensure_ascii=False, indent=2) + "\n"
    if check:
        if out != en_path.read_text(encoding="utf-8"):
            print("en_us.json is out of date: run scripts/gen_lang.py")
            sys.exit(1)
        return
    en_path.write_text(out, encoding="utf-8")
    print("en_us.json: %d texts (%d from the Java)" % (len(made), sum(k.startswith("cityworld.say.") for k in made)))
    for name, piece in unused:
        print("  put together at run time, no key (%s): %r" % (name.split("/")[-1], piece[:70]))
    # a language's other countries take its file until one has its own: a copy, marked, written again each run
    for source, others in VARIANTS.items():
        whole = LANG / (source + ".json")
        if not whole.exists():
            continue
        text = json.loads(whole.read_text(encoding="utf-8"))
        for name in others:
            copy = LANG / (name + ".json")
            if copy.exists() and COPY_OF not in json.loads(copy.read_text(encoding="utf-8")):
                continue  # somebody's own translation: left alone
            copy.write_text(json.dumps({COPY_OF: source, **text}, ensure_ascii=False, indent=2) + "\n",
                            encoding="utf-8")
    wrong = 0
    for other in sorted(LANG.glob("*.json")):
        if other.name == "en_us.json":
            continue
        theirs = json.loads(other.read_text(encoding="utf-8"))
        if COPY_OF in theirs:
            continue
        missing = [k for k in made if k not in theirs]
        behind = [k for k in theirs if k not in made]
        print("%s: %d of %d translated, %d missing, %d left behind" % (other.name, len(made) - len(missing), len(made),
                                                                        len(missing), len(behind)))
        for k in behind:
            print("  left behind: %s = %s" % (k, theirs[k][:60]))
        # a place the game fills must be there as often as in the English, plain (%s) or all numbered (%1$s)
        for k, english in made.items():
            if k not in theirs:
                continue
            plain = len(re.findall(r"(?<!%)%s", theirs[k]))
            numbered = set(re.findall(r"(?<!%)%(\d+)\$s", theirs[k]))
            want = len(re.findall(r"(?<!%)%s", english))
            lone = re.search(r"(?<!%)%(?![s%]|\d+\$s)", theirs[k].replace("%%", ""))
            if (plain and numbered) or (plain != want and len(numbered) != want) or lone \
                    or any(not 1 <= int(n) <= want for n in numbered):
                print("  PLACES differ: %s\n      en: %s\n      it: %s" % (k, english[:90], theirs[k][:90]))
                wrong += 1
    if wrong:
        sys.exit(1)


if __name__ == "__main__":
    main()
