# Parity with GregTech 6.17.07

"Done" means a test compares it with the exported data in `reference/`, or it was checked by hand against the original.

## Status

| System | Status | Notes |
|---|---|---|
| Material data | Done | All numeric values, colours, compositions and flags load from the export |
| Material forms | Done | All 468 "prefixes" |
| Material items | Partly | All 56,083 are registered with their names, textures, tints and stack sizes. Behaviour is missing, see below |
| Creative tabs | Partly | One per form, hidden materials left out. Order inside a tab follows the original ids |
| Material tags | Partly | Every form and material has one. Alternative names ("AnyCopper", "Aluminum") are missing, except the groups that hammers and anvils are crafted from |
| Ore and storage blocks | Missing | 27,900 combinations; needs a design that avoids block entities |
| Fluids | Missing | |
| Anvil recipes | Partly | All 7,536 recipes without random results match, as do 515 for bending on the wide end. 12 for Energium crystals wait for batteries. The 1,680 + 208 with a chance for scrap and all bending on the thin end are missing |
| Hammer recipes | Partly | Crushing ore is checked by hand. The 309 fixed recipes for stone, glass and other blocks are missing |
| Other machine recipes | Missing | Exported: see `reference/SUMMARY.md`. The original picks 272 clashing results by chance; tests must accept each variant in `order-dependent.json` |
| Crafting and smelting | Partly | Only hammers and anvils, see below. Exported |
| Tools | Partly | Only the hard hammer. Durability matches the export for all 941 exported head and handle combinations |
| Anvils | Partly | All 35, with their durability and names. 32 can be crafted |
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

## Known gaps in the hard hammer

- Enchantments that some materials give their tools (a steel hammer has Sharpness II). `materials.json` does not contain them
- Blocking with right click, prospecting, the death message, and the sound when used in a crafting grid
- Hammer heads from gems need a file, and wooden ones a saw and a drill. None of these tools exist yet
- Mined vanilla ores are only crushed once `MaterialItemLookup` knows what they are made of
- Special cases for other mods and dimensions

## Known gaps in anvils

- Items lie flat on the anvil. The original shows little ingots, plates and gems
- The recipe viewer symbol on the foot, and opening the recipe viewer by clicking there
- Turning the anvil with a wrench and reading its durability with a magnifying glass
- Blackstone, black granite and red granite anvils have no recipe, because their stone blocks are missing. The original had none for blackstone either without other mods
- Nobody has looked at the hammer and the anvils in the game yet; only the files behind them are tested

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
- Shaped crafting recipes also work mirrored, as always in current Minecraft. The original only allowed that for some.
- A tool that breaks while hitting a creature breaks at once, not on the next use.
- Attacks have the short cooldown of an empty hand, because current Minecraft has no attacks without one.
- The steel, black steel, blue steel, red steel and tungsten anvils are named after that material, not after the group of similar ones. Both look and work the same.
