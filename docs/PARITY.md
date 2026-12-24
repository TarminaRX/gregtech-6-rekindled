# Parity with GregTech 6.17.07

"Done" means a test compares it with the exported data in `reference/`, or it was checked by hand against the original.

## Status

| System | Status | Notes |
|---|---|---|
| Material data | Done | All numeric values, colours, compositions and flags load from the export |
| Material forms | Done | All 468 "prefixes" |
| Material items | Partly | All 56,083 are registered with their names, textures, tints and stack sizes. Behaviour is missing, see below |
| Creative tabs | Partly | One per form, hidden materials left out. Order inside a tab follows the original ids |
| Material tags | Partly | Every form and material has one. Alternative names ("AnyCopper", "Aluminum") are missing, except the groups that tools, anvils and machines are crafted from |
| Ore blocks | Partly | All 6,798 ores in vanilla stone, sandstone, netherrack, end stone, gravel, sand and red sand, including the rubble ("broken") ones. Other stones and small ores are missing, see below for the rest |
| Storage blocks | Missing | Can use the design of the ore blocks |
| Machine casings | Partly | All 836, as blocks. Material tooltips and the light of glowing materials are missing |
| Fluids | Missing | Only the fluid display item, the icon for recipes that make nothing but fluids |
| Anvil recipes | Partly | All 7,536 recipes without random results match, as do 515 for bending on the wide end. 12 for Energium crystals wait for batteries. The 1,680 + 208 with a chance for scrap and all bending on the thin end are missing |
| Hammer recipes | Partly | Crushing ore is checked by hand. The 309 fixed recipes for stone, glass and other blocks are missing |
| Other machine recipes | Missing | Exported: see `reference/SUMMARY.md`. The original picks 272 clashing results by chance; tests must accept each variant in `order-dependent.json` |
| Smelting | Partly | 715 of 1101 recipes, 15 more are vanilla's own. See below |
| Crafting | Partly | 14,947 of 15,214 recipes for tools, their heads, rods, bolts, screws, rings, gem plates, casings, burning boxes and ovens match, and so do the 6,574 ways to put a head on a rod. Anvils as well. See below for what is left. Everything else is exported |
| Tools | Partly | Sword, pickaxe, shovel, axe, hoe, saw, hammer, wrench, file, screwdriver, knife, chisel and hand drill. Durability matches the export for every exported combination |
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
- Mined vanilla ores are only crushed once `MaterialItemLookup` knows what they are made of
- Special cases for other mods and dimensions

## Known gaps in the other tools

- Enchantments from the material, death messages and crafting sounds, as for the hammer
- All other tools, among them soft hammer (which wooden hammer heads are for), monkey wrench, crowbar, wire cutter, spade, club, magnifying glass, pocket and electric tools
- **Wrench:** turning vanilla blocks such as pistons, chests and furnaces, taking them and workbenches apart, and the grid drawn on blocks that shows where to click. Vanilla pistons, redstone lamps, hoppers, dispensers and droppers can be mined with it
- **Screwdriver, file, chisel, hand drill and knife:** using them on blocks. They mine and craft
- **Shovel, pickaxe, axe and saw:** placing torches, saplings and workbenches from the inventory, plugging leaks, and making beams out of logs. The shovel does not scoop ashes yet
- **Axe:** the fast decay of leaves around a felled trunk, and sticks from dead bushes
- **Sword and knife:** grass from tall grass and sticks from dead bushes, and blocking
- What tools can mine follows the block tags of today where the original asked for the "material" of a block

## Known gaps in crafting

- 249 recipes for the forms above need items that do not exist yet, nearly all of them GregTech's own planks, logs and beams
- 9 rings that a knife cuts from plates of wax and rubber, 9 sticks from petrified rocks, flint arrow heads
- Making sticks from two planks gives the 4 sticks of vanilla, not 2 of the kind of wood
- Woods that are newer than 1.7.10 have none of the recipes for planks and logs

Recipes that exist, but cannot be used in survival yet. `SurvivalRouteTest` works this out, assuming all ores can be found:

| Result | What is missing |
|---|---|
| All plates of metal, and so wrench, file and saw | The anvil recipe for plates, which has a chance for scrap (see "Anvil recipes") |
| 11 burning boxes: all but lead and bismuth | Ingots of bronze, steel, Invar, chromium, titanium, tungsten, tungstensteel, tantalum hafnium carbide, netherite, arsenic copper and arsenic bronze. All need the smelting crucible or later machines |
| 13 dense burning boxes | Dense copper plates, which need a compressor, extruder, welder or similar. Most also need the ingots above |
| 4 ovens | Machine casings of steel, Invar, titanium and tungsten carbide, for the same reason |

## Known gaps in anvils

- Items lie flat on the anvil. The original shows little ingots, plates and gems
- The recipe viewer symbol on the foot, and opening the recipe viewer by clicking there
- Reading its durability with a magnifying glass
- Blackstone, black granite and red granite anvils have no recipe, because their stone blocks are missing. The original had none for blackstone either without other mods

## Known gaps in burning boxes and ovens

- **Tools:** shovel (scooping ashes safely), screwdriver (input and output modes), monkey wrench (switching automatic input and output), soft hammer (reset) and magnifying glass. A fire extinguisher only needs the item ability `GTItemAbilities.EXTINGUISH`
- **Fluids in ovens:** cooking oil, which gives one more piece of meat, and liquid experience. The two fluid slots of the screen are empty pictures
- **Fuel:** material items do not burn yet, because they have no burn time. Raw ore will then need the ore multipliers in its ashes. Wooden items newer than 1.7.10 leave no ashes unless a tag covers them
- Settings for machines that break or explode from too much energy (off by default in the original), and all damage by rain, water, fire and thunder
- Switching machines on and off, covers, paint, custom names, tooltips, protective suits against heat
- Contents destroyed by explosions; normal drops apply instead
- The 30% chance of flint and steel applies to burning boxes only, not to fire in general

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
- Vanilla copper ingots and raw copper count as copper in crafting recipes, because they share a tag. Anvils do not know them.
- Machine casings need a pickaxe of their mining level, where the original only asked that of its own tools.
- Shaped crafting recipes also work mirrored, as always in current Minecraft. The original only allowed that for some.
- A tool that breaks while hitting a creature breaks at once, not on the next use.
- Attacks have the short cooldown of an empty hand, because current Minecraft has no attacks without one.
- The steel, black steel, blue steel, red steel and tungsten anvils are named after that material, not after the group of similar ones. Both look and work the same.
- With the Polymorph mod installed, a button in ovens chooses between recipes that use the same item. Without it, the first recipe wins as before. Polymorph can only show results as items, and recipes with the same main result as one option.
- Fuel values are those of the current Minecraft version.
- The full energy buffer of a machine never accepts a negative number of packets, which the original does in rare cases.
