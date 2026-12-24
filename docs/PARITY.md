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
| Ore blocks | Partly | All 6,798 ores in vanilla stone, sandstone, netherrack, end stone, gravel, sand and red sand, including the rubble ("broken") ones. Other stones and small ores are missing, see below for the rest |
| Storage blocks | Missing | Can use the design of the ore blocks |
| Fluids | Missing | Only the fluid display item, the icon for recipes that make nothing but fluids |
| Anvil recipes | Partly | 9,216 of 9,228 match, including the chance for scrap. The other 12, for Energium crystals, wait for batteries. All 723 for bending on the wide end and all 507 on the thin end match |
| Hammer recipes | Partly | Crushing ore is checked by hand. Of the 309 fixed recipes, all 34 for vanilla blocks match. 272 wait for the original's 17 stones with 16 variants each, and 3 for the modules that generate stone, basalt and blackstone |
| Random recipe results | Done | Each piece has its own chance, as in the original. The anvil, the hard hammer and basic machines use it, but no recipe of the current machines needs it yet |
| Other machine recipes | Missing | Exported: see `reference/SUMMARY.md`. The original picks 272 clashing results by chance; tests must accept each variant in `order-dependent.json` |
| Smelting | Partly | 715 of 1101 recipes, 15 more are vanilla's own. See below |
| Crafting | Partly | Only hammers, anvils and the brick burning box, see below. Exported |
| Tools | Partly | Only the hard hammer. Durability matches the export for all 941 exported head and handle combinations |
| Anvils | Partly | All 35, with their durability and names. 32 can be crafted |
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

## Known gaps in ore blocks

- Ores in all other stones, bedrock and mud, and the small ores
- Burning: ores of flammable materials do not catch fire
- Exploding: explosive ores have no blast resistance, but do not explode themselves. Alkali metal ores do not react with water
- Tooltips (gravity, blast resistance), and what the magnifying glass and prospector tools say
- An ore that was renamed in an anvil loses its name when placed
- Ores are not generated in the world
- Mining level 5 and above (adamantium, adamantine and vibranium ores) needs a hard hammer that is good enough. Pickaxes for it do not exist yet

## Known gaps in the hard hammer

- Enchantments that some materials give their tools (a steel hammer has Sharpness II). `materials.json` does not contain them
- Blocking with right click, prospecting, the death message, and the sound when used in a crafting grid
- Hammer heads from gems need a file, and wooden ones a saw and a drill. None of these tools exist yet
- Mined vanilla ores are only crushed once `MaterialItemLookup` knows what they are made of
- Obsidian, netherrack, end stone and nether bricks of other mods are not smashed. The original accepts anything registered under those names
- Special cases for other mods and dimensions

## Known gaps in anvils

- Items lie flat on the anvil. The original shows little ingots, plates and gems
- The recipe viewer symbol on the foot, and opening the recipe viewer by clicking there
- Turning the anvil with a wrench and reading its durability with a magnifying glass
- Blackstone, black granite and red granite anvils have no recipe, because their stone blocks are missing. The original had none for blackstone either without other mods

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

## Known gaps in the fluid display

- Tooltip lines about materials, density, luminosity, viscosity, fuel value and hazards
- Filling tanks by right-clicking them in creative mode, and the creative tab that lists every fluid

## Known gaps in smelting

- 371 recipes need items that do not exist yet: stone types, dust blocks, food, ceramics and tools
- Recipes that vanilla has as well keep vanilla's experience, where the original often gives none

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Every ore is a block of its own, without a block entity. Pistons still cannot move ores, as in the original.
- The `OreBlocks` setting, which shows the ores of every ground in creative tabs, is missing. Its default (stone only) applies.
- Mining level 4 is netherite, a material that 1.7.10 did not have. Higher levels have the tags `gregtech:needs_level_5_tool` and so on, and no vanilla tool can mine them.
- Falling ores also break through what vanilla sand breaks through today, such as tall grass, and shed dust particles.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
- Shaped crafting recipes also work mirrored, as always in current Minecraft. The original only allowed that for some.
- A tool that breaks while hitting a creature breaks at once, not on the next use.
- Hammers smash only blocks that 1.7.10 had. Newer ones, such as red sandstone, tinted glass, blue ice and vanilla's andesite, are harvested normally. So are mushroom stems, because one block replaced the brown and the red one, which gave different mushrooms.
- Attacks have the short cooldown of an empty hand, because current Minecraft has no attacks without one.
- The steel, black steel, blue steel, red steel and tungsten anvils are named after that material, not after the group of similar ones. Both look and work the same.
- With the Polymorph mod installed, a button in ovens chooses between recipes that use the same item. Without it, the first recipe wins as before. Polymorph can only show results as items, and recipes with the same main result as one option.
- Fuel values are those of the current Minecraft version.
- The full energy buffer of a machine never accepts a negative number of packets, which the original does in rare cases.
