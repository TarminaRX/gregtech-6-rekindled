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
| Ore and storage blocks | Missing | 27,900 combinations; needs a design that avoids block entities |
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

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
