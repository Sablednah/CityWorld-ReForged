# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A fork of **CityWorld** — originally a Bukkit/Spigot 1.14 plugin that procedurally generates worlds
full of cities, roads, buildings, mines, sewers, farms and nature — ported to a modern **NeoForge**
mod, since v5.11.0 to **MinecraftForge on 1.20.1**, and since v7.7.1 to **Fabric** on every version. The port is built in place at the
repo root; the original Bukkit project was removed from the working tree and lives on in git history
as the reference implementation.

**Read `PORTING.md` first.** It is the living plan and the source of truth for decisions, progress,
verified API notes, and what to do next. Start at its "Resume here" section.

| | |
|---|---|
| Minecraft | **this checkout** 1.21.11 — six versions ship (1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3), each on two loaders: twelve jars |
| Loader | NeoForge 21.11.42 here; **MinecraftForge 47 on the 1.20.1 line only**; Fabric on all six versions (since 7.7.1), each a branch of its own |
| Java | 21 here — **17 on 1.20.x, 21 on the 1.21 lines, 25 on 26.1+** |
| Build | Gradle + ModDevGradle (`net.neoforged.moddev`; the 1.20.1 line adds its `legacyforge` addon); Loom on the Fabric lines |
| Licence | **GPL-3.0-only** (see below — non-negotiable) |
| Branch | work happens on `master` (the `neoforge-port` branch was merged into it and deleted) |

## ▶ Resume here (2026-12-26): v8.0.0 is released; a Fabric fix waits for 8.0.1, after one more change

**Next (owner, 2026-12-26, asked whether to release 8.0.1 for the two Fabric lines): "ok we'll do another change
before that".** So no 8.0.1 yet: the change he then named is **language support** (below), it goes in first, and the
Terrarium spawn fix ships with it. Master is ahead of origin, NOT pushed: a few docs commits and the language-support commit (a push of that one
runs CI, and makes the issue form and the guide live).

### The owner's orders of 2026-12-26 (late), in his words: do them in this order

"ok structures works. So this is good to go. so bunch of stuff: can we do pirate, Shakespearian, and lolcat
translations. port it over and lets get it released. then two new jobs: CyberPunk - make it work on latest
cityworld - with roads and railways - and make maglift trains to run in the railways. - a new rail that is just
regular rail with new model/texture to look like maglift track. And maglift trains to run overground and then same
but a monorail track and cyberpunk metro trains for the subway. Then a new add on mod for cityworld. A one stop set
of "stuff" - So cityworld is server only. But this pack will be the client addon. All the stuff thats extra blocks
that needs client side. A lot of this can be stolen from cyberpunk world. so to include to start with:" The list
came in his next message and is kept word for word in memory `cityworld-client-addon-city-stuff`.
1. Pirate (`en_pt`), Shakespearean (`enws`) and LOLCAT (`lol_us`) as languages, both kinds of file.
2. Port language support to the eleven other lines, then RELEASE 8.1.0 (his word: this is the go-ahead to push and
   release; the two Fabric Terrarium spawn fixes ride along; the `#translations` pin goes up with it).
3. Cyberpunk on current CityWorld (roads, railways), maglev track and trains, monorail and metro trains.
4. The new add-on of city blocks, furniture, vehicles and an ATM, **"CityWorld: City Kit"** (his name), then the add-ons' translations (agreed earlier, after the main mod).

**Update 2026-12-27 02:55:** master c4e4a357 (joke languages, `{th}`), self-test PASS, 278 keys. ALL ELEVEN lines
ported, self-tested PASS (each report's `language.*` values equal master's; the keys only master has are the dev
mods' and 1.20.1's missing structures; road counts differ a little on some lines, as a 12-22 report of mc1.21.1
already did) and COMMITTED locally, one commit a line, "Language support, from master 04fc3be4 and c4e4a357".
Nothing pushed. Left before the release: a production Fabric client on Vivo (`~/dev/CityWorld-addons-fabric/go.sh
<line> <shots>`; first line `customize city 2 4 create` makes a world from the screen), then bump, build, scan,
push lines then master, CI, tag, release, wiki, announcer, fleet, the `#translations` pin. The text below is older.

**Update 2026-12-26 23:35:** the three joke languages are written and pass `lang_check.py` (mine); master has
them UNCOMMITTED with a `{th}` place for `format.ordinal` (English ending), compiled, its self-test running.
Snapshot of that is `~/.cache/cityworld-base-r25/src`, carried to the seven ported lines with `port-rail2.py ...
--base r24 --src r25 --ours worktree` (**`--ours worktree`, or an uncommitted round is lost**). Ported, compiled
and checked by me (registry, bind, `checkLanguage`, hook): mc26.1, mc26.2, mc26.3 and their Fabric lines,
mc1.21.11-fabric. **The tool's resolvers for `CityWorldRegistries` and (Fabric) `CityWorldServerEvents` DROP the
new registry and its bind silently: the agents added both by hand; never rerun the tool over those two files.**
The 1.21.1 pair is ported and checked the same way (its 24 Create/MTR Customize texts have no key: English in
every language, a known gap). An agent is still on mc1.20.1 + mc1.20.1-fabric. Self-tests run in two lanes
(`selftest-lane2.sh`, queue `~/.cache/cityworld-roads710/rail-port2/queue.txt`, verdicts
`~/.cache/cityworld-roads710/verdicts-rail2/<line>.txt`): append `<line>:<jdk>` to the queue. Nothing on any line
is committed yet.

**State of those orders (2026-12-26, 23:10), for a session that picks this up:** master's language support is
commit 04fc3be4. Agents are writing `en_pt`, `enws`, `lol_us` (two files each, to
`~/.cache/cityworld-lang/translate-brief.md` + a joke-language note; check each with `lang_check.py <lang>`, then
`gen_lang.py`, `gen_world_lang.py`, a master self-test). The PORT: base `~/.cache/cityworld-base-r23/src` (master
c55d05df, what the lines carry), target `~/.cache/cityworld-base-r24/src` (04fc3be4); agents work to
`~/.cache/cityworld-lang/port-brief.md`, one Minecraft version each (NeoForge line then Fabric), compile only, no
commits. Mine afterwards on every line: read the diff of `WorldTypeLock`, the registry and the self-test; the three
joke languages by a second tool round (base r24, a new snapshot); `selftest-one.sh` three at a time; each report's
KEYS against master's (`vsmaster.py`); `mixin_targets_check.py` BAD 0 on Fabric; a production client on Vivo for one
Fabric line at least. Then the release recipe (memory `cityworld-release-and-curseforge`).

### In hand (2026-12-26): language support for 8.1.0, committed on master (not pushed), not on the other lines

Owner: "someone asked for translations. Apparently CityWorld is big in China. Can we add language support". Then, to
my three questions: **"yes go ahead with all three as recommended"** (a new world takes its maker's game language by
itself; machine translations ship, marked as unread by a speaker; this is **8.1.0**, and the Terrarium spawn fix
below rides with it), **"spanish/french/german ... and brazil - so portugese"** as well as Chinese, and **"a place
to ask people to add and correct translations"**: that is `TRANSLATING.md` (also the wiki page Translating) and the
issue form `.github/ISSUE_TEMPLATE/translation.yml`. **Three kinds of text, each its own way:**
- **The screens and the command replies:** the reader's own game language. `Support/Say.tr("English %s", args)` makes
  the key from the English and sends the English as the fallback, so nothing ever shows a raw key.
  `scripts/gen_lang.py` collects every text into `assets/cityworld/lang/en_us.json`, says what each language lacks,
  and writes the regional copies (`es_mx` from `es_es`, marked `cityworld.copy_of`). **A Customize row's label is
  its identity** (the short list, the style locks): `Say.english(component)` gives the English back.
- **What is written into the world** (signs, street, place, people's, shop, mall, mine and hospital names, the
  landmark announcements, a book): the WORLD's language. One file a language, `data/<ns>/cityworld/language/<lang>.json`
  (datapack registry `cityworld:language`, `worldgen/WorldLanguages`): `words`, `lists`, `also` (the other game
  languages it serves). `Support/WorldText` is what the code asks. **Every sign passes one lookup by its English**
  (`SupportBlocks.setSignText`, and the four railway classes through `WorldText.written()`, a thread-local set where
  their drawing is entered): `"SUBWAY"` is `sign.subway`, a number is `{n}`. So a new fixed sign needs no key in the
  Java, only a line in `scripts/gen_world_lang.py`'s `SIGNS`. `language/en_us.json` is the REFERENCE that script
  writes (every key with its English), never a language. Names that English joins from adjective and noun are whole
  lists in a language (`WorldText.named`, picked by the English name's hash: **no extra draw, so the same seed
  builds the same world in every language**).
- **Which language a world is in:** `naming.language` where set (the Customize row "Signs and names"; `en_us` is
  English on purpose), else the generator's `language` stamp, written by `client/WorldTypeLock.stampLanguage` on the
  Create World screen from the player's game language, else English. A dedicated server has no stamp: its settings.
- Why the world's language and not the reader's: a sign is a string in the save, cut to fit and decayed letter by
  letter, and the API, JourneyMap and the commands hand the same name on.

**Gates for this work:** `scripts/gen_lang.py --check`, `scripts/gen_world_lang.py` (exit 1 on a key the code never
asks for), the self-test's `language.*` keys (a street, place, person, shop and three signs in every language, each
part different from the English; the reference's keys are the ones the code makes), English names unchanged
(`~/.cache/cityworld-lang/Names.java`, 19,476 names, sha256 e6dc725f...), and `scripts/sign_scan.py <region dir>
--latin` on a language world (what is still English in the save).

**Measured 2026-12-26 (master, the working tree):** the self-test PASSES twice running (275 keys: 8.0.0's plus
seven `language.*`; plan hashes and `roads.laid` are 8.0.0's; the dozen values that differ between the two runs,
flowers and frames among them, differ by themselves); English names hash the same; a probed world in each of the
five languages read back from its save has no English fixed word on a sign (117 signs each; the Chinese one has no
Latin letter at all); a real client on Vivo in `zh_cn` logged the stamp on the Create World screen and drew the row
"告示牌与名称: 自动（简体中文）" (picture `~/.cache/cityworld-lang/customize_auto_zh.png`). **Not seen on a client:**
a world CREATED from that screen (the stamp's save and reload is the self-test's `language.stamp`), any language
but Chinese on the screens, the in-world signs of the four new languages. The jar is DEPLOYED to the owner's
`CityWork-ReForged` (his word, 2026-12-26; over 8.0.0, stamp `DEPLOYED-lang-8.1-test-c55d05df-dirty`): his to try.
The four new languages were written by agents to `~/.cache/cityworld-lang/translate-brief.md` and checked with
`lang_check.py <lang>` beside it; `probe-langs.sh` there makes the per-language worlds in the side build.

**At the 8.1.0 release, besides the usual recipe:** post and pin the `#translations` message (its text is approved
and kept word for word in memory `cityworld-language-support`), and tell the owner the CurseForge page has a new
section to paste ("In your language").

**Found by the owner in game (2026-12-26, Chinese):** the Structures screen named vanilla's sets in English (fixed:
the twenty names and the three realms are texts in `gen_lang.py`'s `EXTRA`; another mod's sets keep their id's
name; built and deployed to his instance, not seen on a client by me); the Terrarium add-on's rows are English
because an add-on's rows are its own text (`api.CustomizeRows` takes Components: the add-on must ship its own lang
files, as must Compass, Zoo and Cyberpunk). **He said yes to translating the add-ons, AFTER the main mod is done**
("lets get main done first"); he has more CityWorld changes and another add-on coming first; the world type reads "CityWorld" on purpose (a name).

**Not done:** master is not pushed (his word: "commit it on master", no more); nothing is on the eleven other lines (the port must carry `WorldTypeLock`'s hook
in each Fabric dialect, and the 1.20.1/1.21.1 sign-text formats); the map tooltips (`CityWorldNetwork.describe`,
`CityPlanOverlay.tooltip`) and schematics' own signs stay English; the Discord channel `#translations` exists (the owner made it, 2026-12-26; to read or post
there see memory `sablecraft-discord-bot`, and show him a post's text first); no speaker has read any language. The measured state of this round is in memory
`cityworld-language-support`.

Tag `v8.0.0` at master `2ec87996`: railways, road kinds, widths and verges, highways between towns, twelve jars. Every
line is committed and pushed, and the owner has pasted the CurseForge page. The ids, gates and the release recipe are
in memory `cityworld-release-and-curseforge`. Nothing is half done.

**Everything dated lives in `HISTORY.md`**: each release's record, each arc's design notes, the owner's words, what
was measured and the traps each arc paid for. The entries were moved there verbatim from this file (7.4.0 to 8.0.0 on
2026-12-24, everything earlier on 2026-12-08). Each was true **when written**: "uncommitted" or "not on the lines"
there has since shipped unless a later entry says otherwise. **Grep it before re-deriving anything**; for railways and
roads the long 8.0 account is its first entry.

### The lines, and what carries a change to them

- **A change goes to TWELVE lines**: six Minecraft versions, each on NeoForge (MinecraftForge on 1.20.1) and on
  Fabric. `master` is 1.21.11 NeoForge. Worktrees in `../CityWorld-ReForged-worktrees/`: `mc1.20.1`, `mc1.21.1`,
  `mc26.1`, `mc26.2`, `mc26.3`, and for Fabric `mc1.20.1-fabric`, `fabric-1.21.1` (branch `mc1.21.1-fabric`),
  `mc1.21.11-fabric`, `mc26.1-fabric`, `mc26.2-fabric`, `mc26.3-fabric`. Each line's dialect is in memory
  `cityworld-fabric-port`.
- **A Fabric client change is gated by `scripts/mixin_targets_check.py` on every line, BAD 0.** The server self-test
  loads no client class: three 26.x Fabric lines once crashed at start with every self-test green.
- **Porting master's source to the lines** is by the tools in `~/.cache/cityworld-roads710/tools/` (`port-rail2.py
  <worktree> --base <old master src> --src <new master src>`, a three-way merge in the line's dialect; `lost-hunks.py`,
  `vsmaster.py`, `verdict2.py <line>`, `probe2.sh`). The bases are saved copies of master's `src`
  (`~/.cache/cityworld-base-rN/src`): take a fresh one of master as released before the next round.
- **After any port, compare the self-test report's KEYS and `roads.laid` with master's**, not only pass/fail. Port
  round 8 dropped the highways between towns AND their self-test check from ten lines, and every self-test passed
  (memory `port-merges-drop-hunks-silently`).
- **Create and MTR track, their trains, and the metro in a track mod's track are the 1.21.1 line's own**
  (`integration/`): master has no kits. A port round onto `mc1.21.1` must keep that line's files.
- **The self-test's plan hashes**: c4b95b7c / 5be00684 / fd6df8c0 (the 1.21.1 lines their own, f29cd995 / 5be00684 /
  fa29df71). They plan without road kinds, so they cannot see a road-kind feature; grep every report for
  `populateLots FAILED` too.
- **New generation behaviour is gated on the world's `made_with` stamp**, so an old world does not change: 74 building
  kinds, 75 tubes, 77 the settlement spill, 78 road kinds and all of 8.0.
- **The settings codecs are at sixteen fields** (top level, `Roads`, `Cities`, `Features`): a new setting goes in a
  nested group (`Tail`, `Roads.Kinds`, `decay`).
- **Two worldgen rules 7.6 and 7.8 paid for:** on vanilla land `shift` is only for what is written straight into the
  ProtoChunk (anything through the chunk wrapper or the region is raised already); and reading ANOTHER platmap's plan
  is for drawing only, never while a platmap is planned (it joins itself).
- **Probes while master's `run/` is busy** go to the side copy `~/.cache/cityworld-sidebuild` (port 25630; give
  `JAVA_HOME` and a port in the same call). The dev `run/mods` hold mods that change a measurement (Improvement
  Minecarts, Slash Rails, Railcraft): move them aside for a vanilla number and put them back.
- **`selftest-one.sh` takes over 45 minutes with two running at once**: never wrap it in a short `timeout`.

### Not released yet (after 8.0.0): local commits, NOT pushed; they wait for 8.0.1

- **CityWorld, two Fabric lines:** `mc1.21.1-fabric` 2d7f1842 and `mc1.21.11-fabric` 1048bd90 move a new world's spawn
  on Terrarium Expanded's Earth to its own point (the NeoForge lines' server-started fallback; the spike had left it
  out while Terrarium Expanded had no Fabric build). Self-tests PASS, plans unchanged. It ships in 8.0.1
  (see "Resume here"); until then a Fabric Earth world spawns at 0, 0 in the Gulf of Guinea. Only those two lines
  have Terrarium Expanded, so no other line needs it. The
  released 8.0.0 jars of the two lines are kept in `~/.cache/cityworld-released/8.0.0/`.
  Both fixed jars are DEPLOYED to the test instances `1.21.1Fabric` and `1.21.11 fabric` (2026-12-24, over the same
  version, stamps `DEPLOYED-2d7f1842` / `DEPLOYED-1048bd90`): that is all the owner asked for ("deploy the two
  cityworld fixes"). The Terrarium add-on's 1.1.0 changelog tells Fabric players about the spawn at 0, 0.

### Released 2026-12-25: the add-ons on Fabric (1.1.0 of all three)

Owner, 2026-12-24: "zoo - compass - Terrarium Compatibility - can we make fabric versions of these", then "bump the
versions as appropriate and release add ons". Each add-on has a Fabric branch per line (`mc<v>-fabric`) beside its
NeoForge ones, and one release carries both loaders' jars:
- **CityWorld Compass 1.1.0**: twelve jars, CurseForge 10590001–10590018; also "Seeking the nearest city".
- **CityWorld: Zoo 1.1.0**: ten jars, CurseForge 10590096–10590106; also `sounds/credits.md` in lower case.
- **CityWorld: Terrarium Compatibility 1.1.0**: four jars, CurseForge 10589948–10589952.
All announced. Each repo's upload script now reads a jar's `-fabric` suffix (CityWorld's rule). The account, the
traps and the client rig on Vivo are in memory `cityworld-addons-fabric-port` and each add-on's `CLAUDE.md`; the
tools are in `~/.cache/cityworld-addons-fabric/` (its README lists them). Left for the owner: paste each add-on's
`CURSEFORGE.md` into its page (they now say Fabric); the 1.1.0 add-on jars are in none of his instances.

### Open items carried forward

Each was open when last written: check its entry in `HISTORY.md` before acting.
- **Owner's standing to-dos:** make (almost) every gameplay constant a setting (memory `constants-should-be-configurable`);
  better biome blending (not scoped); the ruined Nether twin's rivers (lava / dry ravines / none, no pick yet).
- **Named as next after roads (owner, 2026-12-16):** the warped forest missing from the ruined Nether with BoP
  installed (memory `cityworld-warped-gone-with-bop`).
- **Compat to look at:** Modern Life (WITH a space, Modrinth `modern-life`, furniture; same mod id `modernlife` as the
  Modernlife economy mod 6.10 supports, so the two cannot share a pack).
- **Waiting on the owner:** the old statue players' real account names or skin PNGs (Joster, Judgement, Knife, Richard,
  Spiritwind, L88t, Carasamara; their hand-built schematics stay meanwhile). Issue #10 (Abyssia) is on hold.
- **His call, not made:** mc26.3's `neo_version` is still 26.3.0.58-beta (the jar runs on 26.3.0.119); the four packs'
  `lowcodefml` deprecation WARN; a 26.4 port.
- **Not built:** building kinds in neighbourhoods and farms (only `UrbanContext` deals them), a police yard with cars;
  a shared corridor for two railway lines into one city; the `Platform` seam into the six NeoForge lines; the
  Cyberpunk mod's preset still stamps 75.

## Licence — important

Upstream CityWorld is **GPL-3**, so this port is a derivative work and **must stay GPL-3**.
GPL-3 → MIT is not permitted. Don't "helpfully" relabel it. (An early `mod_license=MIT` was an
unverified assumption and has been corrected.)

A useful consequence: because we're GPL-3 and Bukkit's API is GPL-3, we **may vendor** Bukkit's
`SimplexNoiseGenerator`/`SimplexOctaveGenerator` (with attribution) to preserve CityWorld's exact
terrain shape. See `PORTING.md`.

## Build & run

There is **no system Java**; the JDKs live in `./tools/` (git-ignored) — `jdk17`, `jdk21` and `jdk25`.
**This checkout (1.21.11) needs JDK 21**; the worktrees need their own (17 for 1.20.1, 25 for 26.x), and
they reach these same JDKs through a `tools` symlink:

```bash
export JAVA_HOME="$PWD/tools/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew compileJava   # fast inner loop while porting
./gradlew build         # -> build/libs/cityworld-<version>.jar
./gradlew runServer     # dev dedicated server
./gradlew runClient     # dev client (needs a display)
```

- `./deploy.sh` builds and copies the jar into the CurseForge test instance
  (`CityWork-ReForged`); it sets `JAVA_HOME` itself.
- The dev server's `run/server.properties` is already set to `level-type=cityworld\:city`, so
  `runServer` generates using our generator. **Delete `run/world` to force regeneration.**
- Gradle can't forward piped stdin to the server console — to verify in-world behaviour, register a
  temporary `ServerStartedEvent` listener that logs what you need, rather than piping commands.
- **Build the version branches in their worktrees, don't switch branches here.** `master` is 1.21.11;
  `mc1.20.1`, `mc1.21.1`, `mc26.1`, `mc26.2` and `mc26.3` are checked out permanently at
  `../CityWorld-ReForged-worktrees/{mc1.20.1,mc1.21.1,mc26.1,mc26.2,mc26.3}` (and the six Fabric worktrees listed
  under "Resume here"), each with a `tools` symlink back to this
  checkout's JDKs (`tools/` is git-ignored, so a worktree has none of its own). Build with an explicit
  `JAVA_HOME` — **1.20.x needs JDK 17, the 1.21 lines need JDK 21, 26.1+ needs JDK 25**. A new Minecraft line is a worktree
  branched from the previous one plus `gradle.properties`/MDG bumps, then compile-fix against the
  decompiled sources; **26.3 was not a one-liner** (PORTING.md "26.3 port — what actually moved": the
  density engine, `ConfiguredFeature`, `buildTerrain`, concurrent registry loading, loot-table schema). `compat/Material.java` is generated per
  branch: a cherry-pick that conflicts on it is resolved by taking the branch's copy and re-running
  `scripts/gen_material.py` there (the template edits live in the script):

  ```bash
  cd ../CityWorld-ReForged-worktrees/mc26.2
  JAVA_HOME="$PWD/tools/jdk25" PATH="$PWD/tools/jdk25/bin:$PATH" ./gradlew build
  ```

  **Why, and it is not just tidiness:** the owner often has a second Claude session working in this
  repo (the sablecraft.co.uk website one). Switching branches in the shared checkout rewrites its
  files underneath it (when `WEBSITE.md` was tracked on master only, a switch tried to delete it and
  aborted — or worse, landed mid-edit). `WEBSITE.md` is now **git-ignored and local-only**: it is the
  note-passing file between this session and the website one, so read and write it freely, never
  commit it. Worktrees keep `master`'s tree still. They share
  the Gradle cache, so a build there is no slower after the first.
- **The ship loop** (used ~30 times in the furniture arc, every trap below hit at least once):
  commit on master → `git cherry-pick <EXPLICIT SHA>` in the worktree (**never `$(git rev-parse
  HEAD)` in a chain — it resolves to the worktree's own HEAD**; hit six times) → **one commit per
  cherry-pick invocation** (multi-commit picks stall the sequencer) → **verify `git log` shows your
  sha before building** (a `| tail -1` once masked a conflict through three "successful" deploys) →
  PALETTES/PORTING/CHANGELOG conflicts resolve `--ours` (docs live on master) → build → deploy →
  `DEPLOYED-$(git log --format=%h -1)` stamp → selftest. F3 shows a jar mtime stamp in-game, so
  "is the game on the new jar" is checkable at a glance.
- **Debugging worldgen: measure, don't hypothesize.** `-Dcityworld.diagnostics=true` sweeps every
  tag pool at startup and shouts empties (the classic silent-fallback bug class);
  `-Dcityworld.probe=<chunkX>,<chunkZ>` (via `JAVA_TOOL_OPTIONS` on `runServer`, seed pinned in
  `run/server.properties`, `rm -rf run/world`) force-generates a region, dumps per-layer block
  tallies + furnishing traces, and halts. The probe solved in two runs what four patch-and-playtest
  rounds could not. Verify fixes by re-probe BEFORE deploying.
  **`-Dcityworld.watch=<x>,<y>,<z>`** (world coords, alongside the probe) logs every write to that cell
  with the CityWorld stack behind it — "who draws this block?" answered in one run (the line-of-blocks
  building was `drawInteriorColumns` through a CENTER stairwell; zero WATCH lines after the fix).
- **⚠ Read `PROBE: dimension <id> generator <class>` BEFORE believing any number from it.**
  Until 2026-09-17 the world presets defined **vanilla** realms (CityWorld's were swapped in by `CityWorldRealms`
  from the Customize toggles, which a dedicated server never goes through), so `runServer` gave a vanilla Nether
  and End — and with BoP installed the wrong world still shows crimson forest and withered abyss, so it looks
  convincingly right. Four probe runs measured the wrong dimension on 2026-09-16 and "proved" a fix using blocks
  vanilla's own surface rules had placed; it was committed, pushed and deployed before the generator line was
  read. The presets now ship CityWorld's Nether and End, so a **fresh** `run/world` has them — one made before
  that, or with its realms switched back, does not, and the line is still the first thing to read.
  `CityWorldChunkGenerator` = ours, `NoiseBasedChunkGenerator` = vanilla (PORTING.md has a
  `run/world/datapacks/` recipe for forcing either), and `-Dcityworld.probe=find:biome:<id>` checks a biome is present before you call its feature
  broken. Three more probe traps, each of which cost a run: the **server watchdog kills any sweep over 60s**
  (it runs as one long tick — set `max-tick-time=-1` in the gitignored `run/server.properties`); a roofed
  dimension's `WORLD_SURFACE` is the *ceiling*; and a small sweep sits in ONE biome, so zero there means
  "wrong place", not "broken".
- **Shape questions need a picture, and there are two that need no client.** `-Dcityworld.probe=survey:end`
  (with `-Dcityworld.probe.dim=minecraft:the_end`) prints the End's *plan* as a chunk map — void, island, road,
  structure — for 10,000 chunks in 5 s without generating one; it found 40-chunk roads across the void and 685
  farms on end stone in its first two runs. `scripts/region_render.py <region dir> x0 x1 y0 y1 z0 z1 out.png`
  renders a generated box as a plan plus a side elevation (kill the server first so the region is flushed;
  1.21.11's End is `run/world/DIM1/region`, 26.x's `dimensions/minecraft/the_end/region`). Block tallies said the
  first End was fine; one screenshot said it was chunk-square slabs. And when "the map says city, the world says
  empty", `-Dcityworld.probe.radius=N` now prints `PLANvWORLD` — per swept chunk, the planned lot class and how
  many blocks stand above the street — which is the disagreement itself, chunk by chunk. The owner's F3 line
  (`context NeighborhoodContext` over `EndNatureLot nature 100%`) diagnosed the levelled-empties bug in one
  screenshot; ask for F3 before hypothesising.
- **Overriding another mod's datapack file takes two things, and each fails differently.**
  (1) `ordering="AFTER"` on an optional dependency in the `neoforge.mods.toml` template — a mod's pack only
  wins a file conflict if it sorts after the mod it overrides; without it the override is a **silent
  no-op** (measured identical block counts either way). (2) A
  `"neoforge:conditions": [{"type": "neoforge:mod_loaded", …}]` guard — the file references that mod's
  objects, and when the mod is absent the reference is unbound, which fails the **whole registry load** and
  **stops the server starting at all** (`Unbound values in registry …`). A dangling *feature* reference is
  fatal; a dangling *tag* entry is merely dropped. The self-test caught this on the two branches that have
  no BoP in `run/mods` — which is exactly why every branch gets tested, not one.
- **⚠ A hang at "Preparing spawn area" is a DEADLOCK until a thread dump says otherwise — and no sweep can
  reproduce it.** 5.16.0's museum podium called `ItemFrame.setRotation(int)`, which notifies comparators through
  the frame's level — the real `ServerLevel` — from a generation worker: `hasChunkAt` → `getBlockState` →
  `getChunk` joins the server thread, which is waiting for that chunk. `hasChunkAt` is true only when the chunk
  already holds a FULL ticket while it decorates (spawn area, teleport, login, forced chunk); a chunk that
  decorates as its neighbour's ring answers false, and every probe, sweep and self-test loads chunks one after
  another, so each had already decorated as a neighbour. The self-test's `checkDirectLoad` (FORCED tickets on a
  whole museum district at once, via `updateChunkForced` — `setChunkForced` loads synchronously and hangs the
  harness itself) is the only check that sees this class. **An entity built during decoration holds the real
  level: read any vanilla method you call on it, and take the overload that does not notify.** To dump the
  owner's hung game from WSL: `tasklist.exe` for the big `javaw.exe` PID, then
  `/mnt/c/Users/darre/.gradle/jdks/eclipse_adoptium-21-amd64-windows.2/bin/jstack.exe <pid>`.
- **A quiet worldgen failure looks like scarcity, and the plan hash does not see it.** `ShapeProvider.populateLots`
  catches every exception and logs `populateLots FAILED`; the platmap then generates as nature. A coin-flip pool
  hook called twice (`garageDoorPool()`) handed `MaterialTags.pick` a null tag, and for half a day every
  industrial district was silently dropped while the plan — measured before population — hashed identical. Grep
  any probe or self-test log for `FAILED` before believing "there is little of X"; `MaterialTags.resolve(null)`
  is now an empty pool, and a hook that rolls odds must be called once.
- **Lot connection keys are positional, and a replaced lot's neighbours keep matching it.** `ConnectedLot`'s key
  comes from the chunk position; flood-filled copies take the source's key; `CivilizedContext.validateMap`
  swaps a `trulyIsolated` STRUCTURE with an isolated neighbour for a fresh backfill lot — which is born with
  the same positional key the copies carry, so a warehouse counted a silo battery as its own wing and drew no
  wall. `isConnected` now also requires the same kind of lot; a lot meant to cluster is not `trulyIsolated`.
- **⚠ Nothing in the shipped jar may be able to stop a server, and no dormant diagnostic code ships either** (the
  rule is in the global `~/.claude/CLAUDE.md`; CurseForge rejected 5.7.0 and 5.8.0 over `server.halt(false)` behind
  developer flags). Here: ending a headless run belongs to the script that starts it (the harness logs
  `SELFTEST: complete`, `scripts/selftest.sh` waits for it and kills the run's **process group**: never the gradle pid
  alone, or an orphaned server holds port 25599 into the *next* run). Every release is gated by `scripts/scan_jar.sh`
  on every jar AFTER it has been proved on a positive (`javap -p -c`, grep `\.halt:|System\.exit:`, and halt()'s
  intermediary names `method_3747` / `method_73822` on Fabric; one `javap -cp . <all classes>` a jar, not one a
  class, which takes over ten minutes). A real positive is `build/libs/cityworld-5.8.0+mc26.1.2.jar` (4 hits); the
  1.21.11 "5.8.0" jar there was rebuilt after the fix, reads 0 and is NOT a control. `Support/Timings` was stripped
  for the same reason: restore it from history for a debugging session, strip it again before shipping.
- **Never compile in a checkout whose dev server or self-test is running.** `runSelfTest`/`runServer`
  run off that checkout's `build/classes`; a `compileJava` mid-run replaces class files under the JVM
  and the harness dies with `NoClassDefFoundError: …CityWorldSelfTest$1`. That is a race, not a code
  fault. Master and each worktree have separate build dirs, so build *another* checkout meanwhile.
- **Furniture mods are three families** (see `PALETTES.md`): Macaw's + Refurbished (tags/data map
  generated by `scripts/gen_furniture_tags.py` — re-run it when THOSE mods update) and Fantasy's
  Furniture sets, which share one vocabulary (`src/main/resources/cityworld/furniture_vocabulary/`)
  and are recognised from the block registry at runtime by `Support/FurnitureSets` — a new set needs
  NO regen or rebuild. Multi-block pieces place through `SupportBlocks.setFurniture` only; both plain
  `setBlock` overloads route declared furniture there, so never bypass it for pool furniture.
- **Two placement rules that each cost a playtest round:** (1) anything drawn between `claimStairs`
  and `drawStairs` (columns, `lightInterior`) must consult `isStairClaimed` — the stairs cut later;
  (2) a "wall" for art/sconces/shelves is `isWallBacking` (full cube, sturdy, not glass, not pooled),
  checked behind EVERY cell of a wide piece, and blocks go before entities (a painting is invisible to
  `isEmpty`, so a chandelier chain went through one).
- **⚠ Every release triggers the release announcer** (owner, 2026-11-24: GitHub ran its half-hourly schedule only
  every 7–11 hours): after the GitHub release, `gh workflow run announce.yml -R Sablednah/release-announcer -f
  repo=Sablednah/CityWorld-ReForged -f tag=<tag> -f dry_run=false`, for the `v*` tag and each add-on tag. The
  schedule is the backstop; an announced release is skipped.
- **⚠ Every release updates the wiki: `scripts/gen-wiki.sh --push`** (owner, 2026-10-26: *"fold 'update the wiki'
  into the rollout process"*). The wiki is GENERATED from `CURSEFORGE-CONFIGURATION.md`, `CURSEFORGE-COMMANDS.md`,
  `PALETTES.md`, `LOOT.md`, `BIOMES.md` (biome mods and biome datapacks, 6.11) and `NODES.md`. It had gone a month and fifteen releases stale, with no loot page and
  none of 5.19–6.8's settings, when a user was about to be pointed at it. So the release recipe is: user-facing
  changes go into those docs in the release's docs commit (a new setting -> its row in CURSEFORGE-CONFIGURATION.md;
  a new or changed loot table -> LOOT.md, and `scripts/gen_style_loot.py`/`gen_shop_loot.py` if generated), then
  after the tag `scripts/gen-wiki.sh` (dry run: read the diff) and `--push`, and tell the website session (WEBSITE.md)
  what changed. A release with "nothing to publish" from gen-wiki is fine; a release that added a setting is not.
- **Fleet deploy: `scripts/deploy-fleet.sh`** (`--dry-run` first). Twelve CurseForge instances carry a
  CityWorld jar — five on 1.21.11 (`CityWork-ReForged`, `MobHealth - Forge`, `Neoforge 1.21.11 - sci
  fi/wasteland`, `Standards`), `26.1.2`, three on 26.2 (`26.2`, `26.2.test`, `BoP+Cityworld`), `26.3`, `1.21.1`
  and **`1.20.1  Forge`** (⚠ TWO spaces in that folder name — `--only` matches the exact basename, so
  `--only 1.20.1` silently matches nothing and reports "no instances carry CityWorld"). The
  fleet is whatever `Instances/*/mods` already holds a `cityworld-*.jar` or `DEPLOYED-*` stamp, so a
  brand-new instance is invisible until one jar is copied in by hand; the
  script reads each instance's Minecraft version from `minecraftinstance.json`, picks the newest
  built jar for it across master + the eleven worktrees, by Minecraft version AND loader (the six Fabric
  instances, made 2026-12-14, take their `-fabric` jars; `--version X.Y.Z` for a release, `--build` to
  build them all first), and stamps `DEPLOYED-<sha|vX.Y.Z>` (vX.Y.Z when the jar's Build-Commit is
  the tag or a "Bump to X.Y.Z" commit). A running game locks its jar ("Permission denied") — the
  script reports SKIPPED and carries on; rerun for that one after the game is closed.
- **Kill the previous `runServer` before starting another.** A backgrounded one keeps the dev port —
  **25599**, not 25565 (`run/server.properties`; the self-test moved off 25565 because it collided
  with another mod's dev server, override with `CITYWORLD_SELFTEST_PORT`). The second run then fails
  with `bind(..) failed: Address already in use` → `Failed to initialize server` → a crash report and
  an NPE in `overworld()` on shutdown. That reads like a code fault and isn't one. Kill it **by PID**
  and confirm the process is gone — `pkill -f "gradlew runServer"` returns success without killing
  the JVM, which then holds `run/world/session.lock` and the next run dies with
  `DirectoryLock$LockException: already locked` instead. Never match a `pkill`/`pgrep` pattern that
  appears in your own command line: it kills your own shell.
- Versions/metadata live in `gradle.properties` and expand into
  `src/main/templates/META-INF/neoforge.mods.toml` at build time — **edit the template and
  gradle.properties, never a generated `mods.toml`**. On the **1.20.1 Forge** line that template is
  `META-INF/mods.toml` instead, and its schema differs: `mandatory=true/false`, not `type="required"`.
- Mod id `cityworld`; `@Mod` entrypoint `me.daddychurchill.CityWorld.CityWorldMod`.
- **⚠ The 1.20.1 Forge line breaks five rules the NeoForge lines let you assume** (full account in
  PORTING.md "1.20.1 **Forge**"; released as v5.11.0):
  1. **`pack.mcmeta` is MANDATORY.** Forge injects no pack metadata, so without that file Minecraft
     discards the **entire mod datapack** — every tag empty, no world preset, no dimension. NeoForge
     synthesises it, so no other branch ships one. One missing file, 21 self-test failures.
  2. **Ship `build/libs`, never `build/devlibs`.** legacyforge writes **same-named jars** to both and
     only `build/libs` is reobfuscated (check the SRG count, not the filename). The dev-mapped one
     installs and loads fine, then crashes at every access-transformed call site.
  3. **Verify an override of a vanilla method by its SRG name**, not the readable one —
     `getScrollbarPosition` ships as `m_5756_`. Grepping the readable name finds nothing and looks
     exactly like "the fix never made it into the build". Map it via
     `build/moddev/artifacts/intermediateToNamed.srg`, and `javap -p -cp .` — the `-cp .` is not optional.
  4. **`scripts/selftest.sh` writes `run/eula.txt` itself.** NeoForge's dev `runServer` accepts the
     EULA; the legacyforge path does not, and a clean checkout has no `run/` at all.
  5. **The `@Mod` class needs a no-arg constructor**; FML injects nothing. Get the bus and container
     from `FMLJavaModLoadingContext.get()` / `ModLoadingContext.get()`.
- **⚠ The workflows live ONLY on `master`, deliberately — so no push to a version branch ever runs CI.**
  Every branch used to carry its own copies, cut at different times and never synced, and they had
  drifted badly: `mc26.1` fired on its own pushes while `mc1.20.1` and `mc1.21.1` did not, `mc26.2` and
  `mc26.3` had no workflow at all, and the version branches' `curseforge.yml`/`modrinth.yml` were still
  the pre-fix copies that hardcoded the NeoForge loader. Deleted from every version branch on
  2026-09-21 (owner's call: *"cant drift if they dont exist"*).
  **The gate is a `master` push**, whose matrix checks out each branch's head (`actions/checkout` with
  `ref: ${{ matrix.branch }}`) — so coverage is unchanged. **Push the version branch FIRST, then
  master**, or the gate tests a tree you are not releasing. Note `paths-ignore: ['**.md', …]`: a
  docs-only commit deliberately fires nothing.
- **The publish scripts key their loader off the Minecraft version** (`1.20.* -> Forge/forge/Java 17`,
  else NeoForge). Both once hardcoded NeoForge, which was invisible until the first non-NeoForge jar.
  The scripts also read a loader suffix off the jar (`+mc1.21.1-fabric` -> Fabric, with Fabric API a required
  dependency); an unknown suffix stops the upload. After an upload read the workflow log's
  `Minecraft <v> = <id>, <Loader> = <id>` line: that lookup needs the API token and cannot be tested locally.

## Reading the original Bukkit source

It is **not in the working tree**. Two ways in:

```bash
# One file, from the last pre-port commit (stable sha; 9827bcf removed the tree):
git show 251078e:src/me/daddychurchill/CityWorld/Support/AbstractBlocks.java

# Or restore the whole reference tree (self-bootstrapping; finds the commit itself):
python3 scripts/gen_material.py     # -> /tmp/cityworld-portgen/bukkit-ref/src/...
```

That script also extracts decompiled Minecraft sources to `/tmp/cityworld-portgen/mcsrc/`. Grep them
to **verify API signatures instead of guessing** — 1.21.11 renamed and reshaped things (see the
"1.21.11 API notes" in `PORTING.md`; e.g. `ResourceLocation` is now `Identifier`).

## Conventions specific to this port

- **Package tree is preserved**: ported code keeps the original `me.daddychurchill.CityWorld.*`
  packages (minimizes churn across ~300 files, keeps attribution). The Gradle group id is lowercase
  `me.daddychurchill.cityworld` — that's fine, it needn't match.
- **Port by mechanical transform, not retyping.** Large files (e.g. the 768-line `AbstractBlocks`)
  were ported by scripting the import/type swaps and then fixing residuals against the compiler.
  Preserve the original logic and comments; keep diffs reviewable.
- **`compat/` holds the Bukkit shims** — the trick that makes this tractable:
  - `Material` — interned wrapper over `Block`/`BlockState` **and** `Item`. Its constant block is
    **generated by `scripts/gen_material.py` — do not hand-edit**; change the generator and re-run.
  - `BlockFace` → vanilla `Direction`; `WoodSpecies` → Bukkit `TreeSpecies`.
  - `Block` → Bukkit's live positioned block (`LevelAccessor` + `BlockPos`).
  - Mappings worth remembering: Bukkit `BlockData` ≡ modern `BlockState`; Bukkit "apply physics" ≡
    vanilla update flags (`UPDATE_ALL` vs `UPDATE_CLIENTS`).

## Architecture being ported

The original funnels nearly all Bukkit block coupling through one seam, which is what makes this
possible:

- **`AbstractBlocks`** → **`InitialBlocks`** (generation side, on `ChunkAccess`) — **done**.
- **`SupportBlocks`** → `RealBlocks`/`RelativeBlocks`/`WorldBlocks`/`CornerBlocks` (decoration side,
  on `LevelAccessor`) — **done**. Rests on one abstract method, `getActualBlock(x,y,z)`.
- **`PlatMap`** — a 10×10 grid of chunks; the unit of city planning. Seed-deterministic (important
  for the multithreaded modern chunk pipeline).
- **`PlatLot`** subclasses (`RoadLot`, `BuildingLot`, `ConnectedLot`, `NatureLot`, …) — one chunk's
  worth of "what goes here".
- **`Context/`** (`DataContext` subclasses) — decide which lots populate a PlatMap.
- **Provider pattern** (`Plugins/`) — `ShapeProvider`, `CoverProvider`, `OreProvider`, `TreeProvider`,
  `LootProvider`, `MaterialProvider`, `PasteProvider`, … selected per world style/environment.
- **`Support/Odds`** — deterministic RNG wrapper; prefer it over raw randomness.

**⚠ The brain is one mutually-recursive cycle** (`ShapeProvider ↔ PlatMap ↔ PlatLot ↔ Context ↔
Plugins ↔ Rooms ↔ Clipboard`) — measured: every seed yields the same 316-file / ~40k-line closure.
**There is no "terrain-only" slice.** Port it as a mass transform in waves plus shims. The cycle's
edges are often thin (single method signatures), so they can be stubbed to break it.

Modern worldgen wraps this in a codec-registered `ChunkGenerator` (`worldgen/CityWorldChunkGenerator`,
registered `cityworld:city`), exposed as both a dimension and a world preset. **The port is complete
and the brain is wired in** — it generates real CityWorld terrain, cities, interiors, mines, caves and
decoration across 13 world styles, on six Minecraft versions across three loaders (1.20.1 on
MinecraftForge; 1.21.1, 1.21.11, 26.1, 26.2, 26.3 on NeoForge; all six on Fabric). It suppresses *most* vanilla
structures/decoration/carvers so CityWorld owns the chunk, with deliberate exceptions: strongholds,
trial chambers and ancient cities are placed (see PORTING.md), and vanilla biome features may decorate
wild land depending on `world.wildDecoration`.

**The other realms (5.9.0) invert that.** The ruined Nether is the overworld's twin (`twin_of`, same plan,
`environment: nether`, decayed harder) on CityWorld terrain. **The End is vanilla's terrain everywhere** —
`vanillaEnd()` (a real `NoiseBasedChunkGenerator` inside ours) fills every chunk, and CityWorld only *reports*
those heights to the planner (`worldgen/EndTerrain`, an exact re-implementation of `NoiseChunk`'s
interpolation, proved column-for-column against `getBaseHeight` by the self-test) so upstream's "buildable =
flat at street level" rule puts cities on island tops. `ShapeProvider_TheEnd` shapes nothing: it terraces the
ground only under built lots plus a 12-block apron, keeps island roads (`keepsIsolatedRoads`), thins by a
regional noise (`settled`; retune with `-Dcityworld.end.settled=<n>` + `survey:end`), and answers no to every
shaft/cave. Its biomes come from the real `TheEndBiomeSource` through `EndTerrain.sampler()` — that is the
only way TerraBlender/BoP End biomes exist, because TerraBlender mixes into that class. **BoP + TerraBlender
are installed only in the `mc26.2` worktree's `run/mods`** — verify any mod interaction there. All 13 world
presets ship both realms by default; the Customize toggles switch either back to vanilla.

**Verify changes with `scripts/selftest.sh`** — a headless dedicated server on a fixed seed that
checks ~88 things and writes a JSON report per Minecraft version. It exists because "looks right in
game" repeatedly disagreed with what the code did; several bugs in this project were a feature
silently doing nothing while looking exactly like working software.

## Reference port

`../MobHealth-Forge` is a completed NeoForge port of another Bukkit plugin by the same author. Its
Gradle setup, `mods.toml` template, config (`ModConfigSpec`), Brigadier commands, and permission
handling are the patterns this project copies. (It's a simple event-driven mod, so it has no
worldgen or registration examples.)
