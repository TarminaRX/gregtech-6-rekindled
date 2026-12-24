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
| Smelting | Partly | 715 of 1101 recipes, 15 more are vanilla's own. See below |
| Crafting | Missing | Exported. Only the brick burning box has its recipe |
| Tools | Missing | |
| Energy | Partly | Heat from burning boxes to ovens |
| Solid burning boxes | Partly | All 27, tested against the original's formulas. See below |
| Ovens | Partly | All 4 tiers, items only. See below |
| Other machines and multiblocks | Missing | Definitions exported in `machines.json` |
| Pipes, wires, covers | Missing | |
| World generation | Missing | |
| Food, crops, bumblebees, books | Missing | |

## Known gaps in material items

- Item tooltips (formula, melting point, amount of material)
- Container items, such as the empty glass tube left behind by a filled one
- Beacon payment, furnace burn time and smelting experience
- Rings and chains wearable as baubles; arrows and bullets that can be fired

## Known gaps in burning boxes and ovens

- **Tools:** wrench (turning), shovel (scooping ashes safely), screwdriver (input and output modes), monkey wrench (switching automatic input and output), soft hammer (reset) and magnifying glass. A fire extinguisher only needs the item ability `GTItemAbilities.EXTINGUISH`
- **Picking up:** the original needs a wrench for metal machines. Until it exists, a pickaxe of the same mining level works
- **Fluids in ovens:** cooking oil, which gives one more piece of meat, and liquid experience. The two fluid slots of the screen are empty pictures
- **Fuel:** material items do not burn yet, because they have no burn time. Raw ore will then need the ore multipliers in its ashes. Wooden items newer than 1.7.10 leave no ashes unless a tag covers them
- Settings for machines that break or explode from too much energy (off by default in the original), and all damage by rain, water, fire and thunder
- Switching machines on and off, covers, paint, custom names, tooltips, protective suits against heat
- Contents destroyed by explosions; normal drops apply instead
- The 30% chance of flint and steel applies to burning boxes only, not to fire in general

Crafting recipes that wait for their ingredients:

| Result | Missing |
|---|---|
| 13 burning boxes, 13 dense burning boxes | Wrench |
| 4 ovens | Wrench, hammer, machine casing |

The brick burning box accepts flint and steel or a fire charge. The original also takes matches, lighters and similar items.

## Known gaps in smelting

- 371 recipes need items that do not exist yet: stone types, dust blocks, food, ceramics and tools
- Recipes that vanilla has as well keep vanilla's experience, where the original often gives none

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
- Fuel values are those of the current Minecraft version.
- The full energy buffer of a machine never accepts a negative number of packets, which the original does in rare cases.
