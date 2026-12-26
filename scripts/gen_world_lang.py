#!/usr/bin/env python3
"""
The English reference for the world's own text: data/cityworld/cityworld/language/en_us.json.

A world is written in ONE language (naming.language, or the language its maker's game was in): its signs, its street,
place, people's and shop names. Each language is one file beside this one (zh_cn.json, es_es.json, ...) with `words`
(fixed words and patterns) and `lists` (what names are put together from). This script writes the English of every
word the code asks for, with the key it asks by, so a translator has the whole list in one place; the game never
reads en_us.json as a language (English is the text in the code), only as that list: the self-test fails a language
file that has a word this list lacks (a misspelt key says nothing in game), and fails this list where a sign's key is
not the one the code makes from its English.

    scripts/gen_world_lang.py            write en_us.json, then say what each language file lacks
    scripts/gen_world_lang.py --check    fail if en_us.json is out of date

A sign's key is made from its English line (Support/WorldText.slug): lower case, every run of other characters one
underscore, a run of digits `n`. So a NEW fixed sign line needs no code: add its English to SIGNS below.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "src/main/resources/data/cityworld/cityworld/language"


def slug(english):
    return re.sub(r"[^a-z0-9]+", "_", english.strip().lower()).strip("_")


def phrase_key(group, english):
    """WorldText.phrase: the first run of digits is the place {n}."""
    m = re.search(r"\d+", english)
    if not m:
        return group + "." + slug(english), english
    return (group + "." + slug(english[:m.start()] + " n " + english[m.end():]),
            english[:m.start()] + "{n}" + english[m.end():])


# Patterns the code fills in. {given} {surname} {n} {direction} {prefix} {name} {suffix}; a "|" parts a sign's lines.
FORMATS = {
    "format.person": "{given} {surname}",
    "format.doctor": "Dr. {surname}",
    "format.ordinal": "{n}",
    "format.street.numbered": "{direction}|{name}|{suffix}",
    "format.street.named": "{direction} {prefix}|{name}|{suffix}",
    "street.numbered": "Street",
}

# Words a language gives only where it needs them: listed so the game knows the key, never reported as missing.
# format.ordinal.<n> is a street number written its own way (French "1re"; any number, not only these).
OPTIONAL = {
    "format.ordinal.1": "1st",
    "format.ordinal.2": "2nd",
    "format.ordinal.3": "3rd",
}

# Every fixed line a sign can carry, as the code writes it.
SIGNS = [
    # streets, roads and towns
    "Welcome to", "Thanks for", "visiting", "STOP", "DEAD END", "SPEED LIMIT", "HIGHWAY", "END", "END OF",
    # the subway and the railways
    "SUBWAY", "Subway", "Station", "\u2193 platforms", "Platform 3", "INTERCHANGE", "terminus", "to",
    "north - south", "east - west", "line below", "Level crossing", "Look out", "for trains",
    # buildings
    "FOR SALE", "TO LET", "enquire within", "Entrance", "Shopping", "Car Park", "Public", "Pay & Display", "Customer", "Parking",
    "The Zoo", "Biodome", "Jungle", "Swamp", "Flower Forest", "Pale Garden", "Cave", "The End", "Nether",
    "Dept.", "A & E", "Radiology", "Maternity", "Outpatients", "Pharmacy", "Cardiology", "Pathology",
    "Physiotherapy", "Oncology", "Paediatrics",
    "Tyrant lizard", "Thunder lizard", "Horned face", "Mammoth",
    "Turtles", "Polar Bears", "Parrots", "Pandas", "Goats", "Frogs", "Foxes", "Camels", "Bees", "Axolotls",
    # under the ground
    "VAULT", "LIFT", "SUB-LEVEL", "Est. 1870",
    # Cobblemon
    "Pok\u00e9mon Gym", "Pok\u00e9mon", "Center", "Fire", "Water", "Grass", "Electric", "Rock", "Ice", "Psychic", "Fighting",
]

# What a shop sells: the word on its sign and in its name.
TRADES = ["Newsagent", "Greengrocer", "Fishmonger", "Butcher", "Apothecary", "Bookshop", "Map seller", "Fletcher",
          "Builder's merchant", "Armourer", "Ironmonger", "Weaponsmith", "Cobbler", "Draper", "Pok\u00e9 Mart"]

# A building kind's name from data (cityworld:building); {place} is the district's name.
BUILDINGS = ["{place} Temple", "{place} Synagogue", "{place} Police Station", "{place} Mosque", "{place} Fire Station",
             "{place} Church"]

# What the chat and the map call a landmark the world announces.
LANDMARKS = ["Bunker", "Campground", "Flying Saucer", "Mine Entrance", "Hot Air Balloon", "Hot Air Balloon, Landed",
             "Shack", "Vault 12", "Vault road 12", "Oil Platform", "Castle", "Radio Tower", "Farmyard Well", "Fish Pond"]

ITEMS = ["Bandage"]

BOOK = {
    "book.behind_the_water.title": "Behind the Water",
    "book.behind_the_water.author": "the Riverbank Kids",
    "book.behind_the_water.page_1": "If you are reading this, you looked where nobody ever looks: behind the falls. "
                                    "That makes you one of us.",
    "book.behind_the_water.page_2": "We hid what we found down here, where the river sings. Take it. You earned it. "
                                    "Just never tell the grown-ups where the water is hollow.",
    "book.behind_the_water.page_3": "Cross our hearts: we never give up, and we never leave a friend behind.\n\n"
                                    "- the Riverbank Kids",
}

# The lists a language may give, and what each is for. English keeps its own, which are the world settings' `naming`
# lists (CURSEFORGE-CONFIGURATION.md), so none is written here. A list that is there and EMPTY means "none of these".
LISTS = {
    "villagerGivenNames": "people's given names",
    "villagerSurnames": "people's family names",
    "professionNames": "family names by profession, as \"librarian:Page\"",
    "streetTerms": "seven entries: a note for yourself, then North, Main, South, West, Central, East",
    "streetPrefixes": "words before a street's name (Mount, Fort); empty for none",
    "streetStarts": "street names, or their first halves",
    "streetNamesAdded": "more whole street names",
    "streetEnds": "second halves joined to a start (Ridge + wood); empty to use the starts whole",
    "streetSuffixes": "Street, Road, Avenue...; the first is the central street's",
    "placeNames": "whole district and town names",
    "placeStarts": "first halves of made-up place names",
    "placeEnds": "second halves of made-up place names",
    "fossilPrefixes": "first halves of a museum skeleton's name",
    "fossilSuffixes": "second halves of a museum skeleton's name",
    "shopPatterns": "a shop's name: {surname} {adjective} {trade}, a | where the sign's two lines part",
    "shopAdjectives": "words for {adjective}",
    "mallNames": "whole names of shopping malls; {place} is a name from placeNames",
    "mallShops.<kind>": "whole names of a mall's shops of one kind ({surname} allowed): music, florist, fashion, hardware, "
                        "grocer, bakery, cafe, books, toys, pets, jeweller, electronics, sports, pharmacy, furniture, gifts, "
                        "art, department, pokemart, food",
    "mineNames": "whole names of mines, a | where the sign's two lines part",
    "hospitalNames": "whole names of hospitals, a | where the sign's two lines part",
}


def reference():
    words = dict(FORMATS)
    words.update(OPTIONAL)
    for group, lines in (("sign", SIGNS), ("trade", TRADES), ("landmark", LANDMARKS), ("item", ITEMS)):
        for english in lines:
            key, value = phrase_key(group, english)
            words.setdefault(key, value)
    for english in BUILDINGS:
        words.setdefault("building." + slug(english), english)
    words.update(BOOK)
    return {"name": "English", "words": words, "lists": {}}


def main():
    made = json.dumps(reference(), ensure_ascii=False, indent=2) + "\n"
    path = FOLDER / "en_us.json"
    if "--check" in sys.argv:
        if not path.exists() or path.read_text(encoding="utf-8") != made:
            print("language/en_us.json is out of date: run scripts/gen_world_lang.py")
            sys.exit(1)
        return
    path.write_text(made, encoding="utf-8")
    words = reference()["words"]
    print("en_us.json: %d words" % len(words))
    bad = 0
    for other in sorted(FOLDER.glob("*.json")):
        if other.name == "en_us.json":
            continue
        theirs = json.loads(other.read_text(encoding="utf-8"))
        have = theirs.get("words", {})
        missing = [k for k in words if k not in have and k not in OPTIONAL]
        unknown = [k for k in have if k not in words and not re.fullmatch(r"format\.ordinal\.\d+", k)]
        lists = theirs.get("lists", {})
        no_list = [k for k in LISTS if "<" not in k and k not in lists]
        odd_list = [k for k in lists if k not in LISTS and not k.startswith("mallShops.")]
        print("%s: %d of %d words, %d lists%s" % (other.name, len(words) - len(OPTIONAL) - len(missing),
                                                   len(words) - len(OPTIONAL), len(lists),
                                                   "" if not no_list else " (none for: " + ", ".join(no_list) + ")"))
        for k in missing:
            print("  missing: %s = %s" % (k, words[k].replace("\n", " ")[:70]))
        for k in unknown + odd_list:
            print("  NOT A KEY the code asks for: %s" % k)
        for k, v in have.items():
            if k in words:
                want, got = set(re.findall(r"\{[a-z]+\}", words[k])), set(re.findall(r"\{[a-z]+\}", v))
                if not got <= want and not k.startswith("format."):
                    print("  a place the English has not: %s = %s" % (k, v))
                    bad += 1
        bad += len(unknown) + len(odd_list)
    if bad:
        sys.exit(1)


if __name__ == "__main__":
    main()
