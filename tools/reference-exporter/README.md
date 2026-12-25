# Reference exporter

Loads the original GregTech 6.17.07 (Minecraft 1.7.10, Forge 10.13.4.1614) and writes its real in-memory data to `reference/`. The port loads that data and is tested against it.

```sh
tools/reference-exporter/run.sh
```

It takes about 25 seconds once the downloads are cached, and needs 3 GB of free memory. To write somewhere else, pass a folder: `run.sh /some/folder`.

You need `old_ver/gregtech_1.7.10-6.17.07.jar`. Everything else, including Java 8, is downloaded into `.cache/` and checked against the hashes in `dependencies.txt`. The pinned Java is for Apple Silicon; elsewhere, set `JAVA8_HOME`.

In another worktree of the repository, link `old_ver/gregtech_1.7.10-6.17.07.jar`, `.cache/downloads` and `.cache/jdk` to those of the main one first. The script only reads them.

Do not run it on 1 or 2 April. GregTech renames things on those days, and the exporter stops if it notices.

## How it works

1. `SrgJarBuilder` renames Minecraft's classes to the names Forge uses at run time, giving a jar to compile against.
2. `ExportTweaker` starts Forge's normal server class loading, with its patches and coremods, but launches `ExportMain` instead of the server.
3. `GameLoader` registers vanilla content, runs every mod loading phase, and calls GregTech's own first-tick handler once. That handler finishes the recipe data.
4. The exporters write the files, then the process exits. `WorldgenSamples` runs last, because it changes the loaded mod.

No Minecraft server, world or network is started, and no `eula.txt` is involved. Each run starts from an empty folder, so configs are at their defaults.

## What to know about the output

- `reference/SUMMARY.md` has the counts, an explanation of each recipe map, and the known gaps.
- **`recipes/` holds only what exists after loading.** Many recipes are created during play, when a player first uses an item. Those are in `recipes-on-demand/`, made by running each handler over every material.
- Amounts are raw, in the original unit (`U` = 648648000 per ingot). NBT is written in the text form modern Minecraft reads, with sorted keys.
- `materials.json` includes every material that any other file refers to. The export fails if one is missing.
- Two runs give identical bytes.
- `worldgen.json` has every world generator with its numbers, and the stone layers. The `lists` of a generator are the lists of the original it is in, such as `GEN_GT` (overworld with stone layers), `GEN_NETHER` or `ORE_END`.
- `worldgen-samples.json.gz` shows what the original's ore generators make of a few chunks, and `small-ore-drops.json.gz` what small ores drop. For these, `SampleWorld` stands in for a world. They are only for tests.
- `reactor-samples.json.gz` shows what the original's nuclear reactors do in every tick, in random groups of cores with random rods and coolants. It is only for tests.
- `bee-samples.json.gz` shows what the original makes of bumblebees: genes of wild ones and their children, every pair of kinds, mutations, and whole lives in both kinds of bumbliaries. It is only for tests.
- `alloys.json`, `molds.json` and `item-contents.json` are what crucibles and molds need beyond that: which alloys to look for and in what order, what each carved shape makes, and what items are made of that are not simply a material in some form. The mixtures themselves are the `alloyRecipes` in `materials.json`.
- `food-stats.json` says what eating an item or drinking a bottle does, `food-doses.json` what vanilla items add to that, `food-items.json` names, stack sizes and more of all food, cans and bottles, and `sandwich-ingredients.json` what a sandwich can hold. Effects marked `foreign` belong to other mods and do nothing without them.
- `drink-stats.json` says what drinking each fluid does, what fits into every bottle and wooden bucket, and what a clouded bottle may turn out to be.
- Files about world generation, crucibles, food and drinks are not counted in `SUMMARY.md`.

## Recipes that vary in the original

When two recipes clash, GregTech keeps whichever it meets first while walking a hash set, and that order changes between launches of the real game. `launch.sh` pins one order so the export is repeatable.

`find-order-dependent.sh` loads the game under three other orders and lists every record that differs in `reference/order-dependent.json`. Run it after `run.sh` if the exporter changes. `inReference` says whether the main export has that record, and `launches` counts how many of the four had it.
