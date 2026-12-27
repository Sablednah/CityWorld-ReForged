# Translating CityWorld

CityWorld speaks more than English since 8.1. This page is for anyone who wants to **add a language** or **correct
one**. You need no programming: a language is two plain text files, and you can test them in your own game without
building anything.

**Where to send a translation or a correction:**
[open a translation issue](https://github.com/Sablednah/CityWorld-ReForged/issues/new?template=translation.yml)
and paste your lines or attach your files. If you know GitHub, a pull request against `master` is just as welcome.
One wrong word is worth reporting: say what it says now and what it should say.

**To ask something first, or to say which language you are working on:** the `#translations` channel on
[the Discord](https://discord.gg/hfgjYSgE7m). Translations themselves are best sent through the issue form, so they
are not lost in the chat (and GitHub can be reached from places Discord cannot).

## Who wrote what is there now

| Language | Files | Written by | Read by a native speaker |
|---|---|---|---|
| English | the mod itself | the authors | yes |
| 简体中文 (Simplified Chinese) | `zh_cn` | machine | **not yet** |
| Español | `es_es` (also used for `es_mx`, `es_ar`, `es_cl`, `es_ec`, `es_uy`, `es_ve`) | machine | **not yet** |
| Français | `fr_fr` (also `fr_ca`) | machine | **not yet** |
| Deutsch | `de_de` (also `de_at`, `de_ch`) | machine | **not yet** |
| Português | `pt_br` (also `pt_pt`) | machine | **not yet** |
| Pirate Speak, Shakespearean English, LOLCAT | `en_pt`, `enws`, `lol_us` | machine, for fun | a joke needs no checking, but a better one is welcome |

Every one of them was written by an AI model and has not been read through by somebody who speaks the language. They
will have mistakes: stiff phrasing, a wrong game term, a name no street would carry. If you speak one of them, reading
it through is the most useful thing you can do, and your name goes in this table.

## The two kinds of text

CityWorld has two kinds of text, and they follow two different languages on purpose.

**1. The screens and the chat: your own game language.** The Customize screens, their tooltips and what the commands
answer follow the language your Minecraft is set to, like any mod. Two players on one server each read their own.

**2. What is written into the world: the world's language.** Street signs, station boards, shop fronts, the names of
streets, districts, towns, people and shops are part of the world itself, saved in its chunks, the same for everyone
who plays there. A world is written in **one** language, chosen when it is made:

- a new single-player world takes the game language of the player who makes it, where CityWorld has that language,
  and English otherwise;
- the row **Signs and names** on the Customize screen chooses another (or English);
- a server sets `naming.language` in its world settings (`"zh_cn"`, `"es_es"`, ...); with none it is English;
- a world made before 8.1 stays English, and chunks already made keep what was written on them.

## File 1: the screens and the chat

`src/main/resources/assets/cityworld/lang/<language>.json`, named as Minecraft names its languages (`ja_jp`, `ru_ru`,
`ko_kr`, `it_it`, ...). Copy [`en_us.json`](src/main/resources/assets/cityworld/lang/en_us.json), keep every key, and
translate the values:

```json
"cityworld.say.teleported_to_the_nearest_city.4d6f0c1e": "Teleported to the nearest city.",
```

- `%s` is a place the game fills in (a name, a number). Keep as many as the English has. If your language wants them
  in another order, number **all** of them in that line: `%1$s`, `%2$s`.
- `%%` is a per cent sign. `\n` is a line break. Keep both.
- Leave command words (`/cityfind`, `tp`), file paths, setting ids and mod names as they are.
- A button is narrow: keep button labels about as long as the English. Tooltips can be any length.
- A key you leave out is shown in English, so a part-finished file is fine.
- The keys with a hash at the end are made from the English text. When the English changes, the key changes and
  the line needs translating again; nothing else moves.

A language's other countries (Mexico for Spanish, Austria for German) get a copy of its file automatically, marked
`"cityworld.copy_of"`. To give one its own wording, send that file without the marker line.

## File 2: the world's own text

`src/main/resources/data/cityworld/cityworld/language/<language>.json`. Look at
[`zh_cn.json`](src/main/resources/data/cityworld/cityworld/language/zh_cn.json) for a finished one and
[`en_us.json`](src/main/resources/data/cityworld/cityworld/language/en_us.json) for every word with its English.

```json
{
  "name": "Español",
  "also": ["es_mx", "es_ar"],
  "words": { "sign.subway": "METRO", "sign.platform_n": "Andén {n}", "format.person": "{given} {surname}" },
  "lists": { "villagerSurnames": ["García", "Fernández"], "streetSuffixes": ["Calle", "Avenida"] }
}
```

- `name` is what the Customize screen shows. `also` lists the other game languages a new world takes this file for.
- **`words`** are fixed words and patterns. A word you leave out stays English.
  - `sign.*`: a line on a sign. A sign line holds about **15 Latin letters** (10 Chinese characters); longer text is
    cut. `{n}` is a number. Signs with two lines are two words that read together (`sign.welcome_to` then the town).
  - `trade.*`: what a shop sells, as on its sign. `building.*`: a building's name, `{place}` is its district.
  - `landmark.*`: what the chat and the map call a landmark. `item.*`: an item's name. `book.*`: a note in a chest.
  - `format.person`, `format.doctor`: a full name from `{given}` and `{surname}`.
  - `format.street.numbered`, `format.street.named`: how a street sign is laid out, a `|` between its lines, from
    `{direction}`, `{prefix}`, `{name}`, `{suffix}`. English reads `South | 2nd | Street`; Chinese is one line,
    `北2街`. `format.ordinal` is how the street's number is written (`{n}e`), and a number that is written its own
    way gets a word of its own: `"format.ordinal.1": "1re"`. `{th}` in `format.ordinal` is the English ending of the
    number (st, nd, rd, th), for a language that counts as English does.
- **`lists`** are what names are put together from. A list you leave out stays English; a list that is there and
  empty means "none of these".

| List | What it is |
|---|---|
| `villagerGivenNames`, `villagerSurnames` | people's names |
| `streetTerms` | seven entries: a note for yourself, then North, Main, South, West, Central, East |
| `streetStarts`, `streetEnds` | street names: a start joined to an end; with `streetEnds` empty the starts are whole names |
| `streetNamesAdded`, `streetPrefixes` | more whole street names; words before a name (Mount, Fort) |
| `streetSuffixes` | Street, Road, Avenue...; the first is the central street's |
| `placeNames`, `placeStarts`, `placeEnds` | district and town names: whole ones, and halves joined without a space |
| `fossilPrefixes`, `fossilSuffixes` | halves of the names under the museum's skeletons |
| `shopPatterns`, `shopAdjectives` | a shop's name from `{surname}`, `{adjective}`, `{trade}`, a `\|` between the sign's two lines |
| `mallNames` | whole names of shopping malls; `{place}` is a place name |
| `mallShops.<kind>` | whole names of a mall's shops, by kind: `music`, `florist`, `fashion`, `hardware`, `grocer`, `bakery`, `cafe`, `books`, `toys`, `pets`, `jeweller`, `electronics`, `sports`, `pharmacy`, `furniture`, `gifts`, `art`, `department`, `pokemart`, `food` |
| `mineNames`, `hospitalNames` | whole names over two sign lines, a `\|` between them |

Names should be ordinary ones that fit the language's main country: no living people, no brands.

## Trying it in your own game

**The screens:** put your `<language>.json` in a resource pack (`assets/cityworld/lang/<language>.json` beside a
`pack.mcmeta`), switch it on, and set the game to that language. `F3 + T` reloads it after an edit.

**The world:** put your file in a datapack as `data/<any name>/cityworld/language/<language>.json` and add the pack
when you create a world (Create World, More, Data Packs). Then pick your language in **Signs and names** on the
Customize screen. A file under your own namespace is laid over CityWorld's of the same language word by word, so a
pack can also correct or add to a language CityWorld already has: that is also how a modpack renames things.
The names are only written as chunks are made, so make a new world (or travel to new chunks) to see a change.

## For maintainers

- `scripts/gen_lang.py` collects every text of the screens and commands into `en_us.json`, says what each other
  language lacks or has left behind, and writes the regional copies. `--check` fails when `en_us.json` is stale.
- `scripts/gen_world_lang.py` writes the world reference `language/en_us.json` and says the same for the world
  files; it fails on a key the code never asks for. A new fixed sign line is added to its `SIGNS`.
- `scripts/sign_scan.py <region dir> --latin` reads every sign out of a saved world: in a Chinese world, what is
  left in English.
- The self-test (`language.*` in its report) writes a street, a place, a person, a shop and three signs in every
  language shipped, and fails where one comes out English.
- Not translated yet: the map tooltips (JourneyMap overlay and the F3 line), signs inside hand-built schematics,
  and text other mods' blocks draw themselves.
