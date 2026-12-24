# Parity with GregTech 6.17.07

"Done" means a test compares it with the exported data in `reference/`, or it was checked by hand against the original.

## Status

| System | Status | Notes |
|---|---|---|
| Material data | Done | All numeric values, colours, compositions and flags load from the export |
| Material forms | Done | All 468 "prefixes" |
| Material items | Partly | All 56,083 are registered with their names, textures, tints and stack sizes. Behaviour is missing, see below |
| Creative tabs | Partly | One per form, hidden materials left out. Order inside a tab follows the original ids |
| Material tags | Partly | Every form and material has one. Alternative names ("AnyCopper", "Aluminum") are missing |
| Ore blocks | Partly | All 6,798 ores in vanilla stone, sandstone, netherrack, end stone, gravel, sand and red sand, including the rubble ("broken") ones. Other stones and small ores are missing, see below for the rest |
| Storage blocks | Missing | Can use the design of the ore blocks |
| Fluids | Missing | |
| Recipes | Missing | Exported: see `reference/SUMMARY.md`. The original picks 272 clashing results by chance; tests must accept each variant in `order-dependent.json` |
| Crafting and smelting | Missing | Exported |
| Tools | Missing | |
| Energy | Missing | |
| Machines and multiblocks | Missing | Definitions exported in `machines.json` |
| Pipes, wires, covers | Missing | |
| World generation | Missing | |
| Food, crops, bumblebees, books | Missing | |

## Known gaps in material items

- Item tooltips (formula, melting point, amount of material)
- Container items, such as the empty glass tube left behind by a filled one
- Beacon payment, furnace burn time and smelting experience
- Rings and chains wearable as baubles; arrows and bullets that can be fired

## Known gaps in ore blocks

- Ores in all other stones, bedrock and mud, and the small ores
- Burning: ores of flammable materials do not catch fire
- Exploding: explosive ores have no blast resistance, but do not explode themselves. Alkali metal ores do not react with water
- Tooltips (gravity, blast resistance), and what the magnifying glass and prospector tools say
- An ore that was renamed in an anvil loses its name when placed
- Ores are not generated in the world, and have no smelting or machine recipes
- Mining level 5 and above (adamantium, adamantine and vibranium ores) needs GregTech tools, which do not exist yet
- Nobody has looked at the ores in a running game. Tests only check that the textures exist and that the game can read the models

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Every ore is a block of its own, without a block entity. Pistons still cannot move ores, as in the original.
- The `OreBlocks` setting, which shows the ores of every ground in creative tabs, is missing. Its default (stone only) applies.
- Mining level 4 is netherite, a material that 1.7.10 did not have. Higher levels have the tags `gregtech:needs_level_5_tool` and so on, and no vanilla tool can mine them.
- Falling ores also break through what vanilla sand breaks through today, such as tall grass, and shed dust particles.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
