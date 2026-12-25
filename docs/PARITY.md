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
| Ore blocks | Partly | All 38,934 normal, small and "broken" ores in 7 vanilla grounds and the 15 rocks that generate, and 1,236 in bedrock. The drops of small ores match the original's own code. See below for the rest |
| Rocks | Done | All 17 rocks in 16 shapes, with slabs for all six sides, moss that grows and burns, chiselling, and the three modules that generate stone. 1,041 crafting recipes match in both directions. The 9 rocks that are ore. Seen in the game |
| Storage blocks | Partly | The blocks of cast metal that basins make, of every material the original has them in. Those of nine ingots, gems, dust and so on are missing |
| Machine casings | Partly | All 836, as blocks. Material tooltips and the light of glowing materials are missing |
| Fluids | Partly | All 683, with their exported numbers, names and textures. They only exist in tanks, drums and the containers of vanilla: buckets, water and potion bottles, mushroom stew. The only bottles of the original are those with mercury, lubricant and cooking oils. Cells and drinking are missing, and so are the few that can lie in the world |
| Anvil recipes | Partly | All 9,228 match, including the chance for scrap. All 723 for bending on the wide end and all 507 on the thin end match |
| Hammer recipes | Done | Crushing ore is checked by hand, and also works for the ores of vanilla. All 309 fixed recipes match |
| Mortar recipes | Partly | Grinding materials: 5,747 of 5,757 match. Fixed recipes: 62 of 561 match, including their chances. The rest waits for items that do not exist yet, see below |
| Random recipe results | Done | Each piece has its own chance, as in the original. The anvil, the hard hammer and basic machines use it, and crushers and sifters need it for many recipes. Mortars use it as well, and roasters |
| Recipes of machines that run on heat | Partly | Every recipe whose items exist matches, and nothing else works. Smelter 20,266 of 22,002, melter 6,196 of 6,791, extruder 314,943 of 325,595, dryer 75 of 217, roaster all 115, distillery all 1,517, fermenter 2,955 of 6,435, crystallisation crucible all 132, laminator 282 of 498, steam cracker all 7,746, catalytic cracker all 3. See below |
| Other machine recipes | Missing | Exported: see `reference/SUMMARY.md`. The original picks 272 clashing results by chance; tests must accept each variant in `order-dependent.json` |
| Smelting | Partly | 778 of 1101 recipes, 15 more are vanilla's own. See below |
| Joining and splitting pieces | Partly | All 183 rules, such as nine nuggets for an ingot or four small piles for dust. They match the export for 57,791 combinations of item and place in the grid. The others wait for storage blocks, wires for redstone and ores in other grounds. See below |
| Crafting | Partly | 19,644 of 20,084 shaped recipes for tools, their heads, buzzsaw blades, rods, bolts, screws, rings, gears, rotors, gem plates, lenses, tiny plates, rounds, fine wire, casings, burning boxes, ovens, mortars, steam boilers, steam engines, the machines that run on them, machines that run on heat, machines that turn, cut, roll and bend, shredders, mixers and their like, molds, extruder shapes, selector tags, fluid pipes, drums, everything that turns, wires and electric machines match, and so do the 6,896 ways to put a head on a rod. Anvils as well. See below for what is left. Everything else is exported |
| Tools | Partly | Sword, pickaxe, shovel, axe, hoe, saw, hammer, soft hammer, wrench, monkey wrench, file, screwdriver, knife, rolling pin, chisel, bending cylinder, wire cutter, magnifying glass, hand drill, thermometer, crowbar, plunger, pincers, scissors, branch cutter and geiger counter. Durability matches the export for every exported combination |
| Electric tools | Done | All 18, with the speeds, damage, wear and power of the original. 21,300 recipes come from 15 rules and match. The bar that shows the charge is an addition. Seen in the game |
| Anvils | Partly | All 35, with their durability and names. 32 can be crafted |
| Mortars | Partly | All 5, with their recipes, the ceramic bowl they are made from and the rolling pin that shapes it. See below for small gaps |
| Energy | Partly | Heat from burning boxes to ovens, crucibles and steam boilers, the strokes of engines to crucibles, rotation from turbines and cranks through axles and gearboxes, electricity through wires, and cold from coolers |
| Solid burning boxes | Partly | All 27, tested against the original's formulas. See below |
| Burning boxes for liquids, gas and fluidized beds, heat exchangers, diesel engines | Done | All 86, compared with the original tick by tick in random runs, with all their fuels and recipes. Seen in the game |
| Automatic hammers and igniters | Done | All 10. They do not reach through extenders |
| Nuclear reactors | Done | Both cores and all 46 rods. 90 recorded runs of the original match in every tick, 23 of them meltdowns. Radiation, the geiger counter and a suit of lead. Seen in the game. Radaway is food and missing. The core of 1x1 has no recipe, as in the original |
| Steam boilers | Partly | All 26 boiler tanks, tested tick by tick against the original's code, and all their recipes. See below |
| Steam engines | Partly | All 28, tested the same way, and all their recipes. See below |
| Steam turbines | Partly | All 15, tested tick by tick against the original's code, and all their recipes. See below |
| Axles | Partly | All 52, with connections, limits, breaking and moving pictures. 51 of 52 recipes match. Seen in the game. See below |
| Gearboxes | Partly | All 13. All 256 ways to put gears and an axle into one are tested against the original's code. 12 of 13 recipes match. See below |
| Rotation transformers, rotation engines | Partly | All 13 of each, tested the same way. 12 of 13 recipes match for each. See below |
| Electric wires and cables | Partly | All 620. How current spreads, loses voltage and burns wires was compared with the original's own code in 3,000 random networks. All recipes for a crafting grid match. Seen in the game |
| Electric dynamos, motors, heaters, engines, coolers, magnets, lasers | Partly | All 35, tested tick by tick against the original's code. All 35 recipes match. Lasers take a tube of CO2. Coolers drive freezers and cryo mixers. See below |
| Electric transformers | Partly | All 9, tested the same way, and all their recipes |
| Batteries, battery boxes | Partly | All 37 batteries and energium crystals, as items and as blocks, and all 20 boxes, tested the same way. All 25 recipes of batteries and all 14 of boxes match, and so do those of battery cells |
| Electric components | Partly | All 80, such as motors, pumps and sensors, with names, pictures and contents. All 70 recipes match slot by slot. Pumps, conveyors and robot arms work as covers |
| Solar panels | Partly | Both, with their recipes. Covers cannot switch them |
| Flux machines, laser absorbers, crystal chargers, power cells, ZPM, long distance transformers | Done | All of them. 4 units of NeoForge's energy are one unit of ours. A ring of flux machines never gains energy. The ZPM has no source, because the original only puts it in dungeons. Seen in the game |
| Magnetism | Partly | All 10 polarizers and magnetic separators, tested tick by tick on an electric magnet. Polarizer 932 of 943, magnetic separator 176 of 179. All crafting recipes match, also magnetic rods by hand. Seen in the game |
| Bath | Partly | 56,724 of 59,855 recipes, among them soldering, galvanizing, washing ore, dyeing and what it decides at runtime. Tested tick by tick. Seen in the game. See below |
| Rubber | Partly | The rubber tree with its resin holes, sap bags, wood and generation in cold forests, and coagulator 3 of 5, autoclave 390 of 392, generifier 9,716 of 10,235. Seen in the game. See below |
| Circuits | Partly | All 9, and 12 things with USB, which scanners write on. Laser engraver 491 of 1,787, laser welder 4,677 of 4,762, all 10 machines with their recipes, tested tick by tick with a real laser. Seen in the game |
| Electric mixer, loom, sifter, slicer, lightning processor | Partly | All 25, tested tick by tick on a battery box. All crafting recipes match. Lightning processor all 12, slicer 6 of 33, which waits for food. Mixer, loom and sifter share the recipes of the others |
| Freezer, cryo mixer | Partly | All 10, tested tick by tick on a cooler with batteries. Freezer 654 of 957, cryo mixer 49 of 57. All crafting recipes match. Frozen logs, ice cream and storage blocks are missing |
| Boxinator, unboxinator, autocrafter | Partly | All 15, with their crafting recipes, tested tick by tick on a battery box. Boxinator 26,711 of 27,291, unboxinator 17,071 of 17,513. The autocrafter works from a plan on a USB stick or a blueprint |
| Nanoscale fabricator, quantum energizer | Done | All 10, with their crafting recipes. Nanoscale fabricator all 64 |
| Matter fabricator, replicator, molecular scanner | Partly | All 11, with their crafting recipes. Matter fabricator all 920, replicator 119 of 307 and any scanned material. Scanning and replicating were compared with answers of the original's own code |
| Printer, visual scanner, plantalyzer, bumblelyzer | Partly | All 20, 15 of their crafting recipes. Books, maps, blueprints and pictures of blocks go onto USB sticks and back onto paper. The original's own books are missing. A plantalyzer has nothing to do without other mods, as in the original, and a bumblelyzer waits for bumblebees |
| Storage blocks, crates | Partly | All 3,307 storage blocks, 483 cast ones and 6,576 crates, with the empty crates. Seen in the game. A crowbar opens them. Slabs of crates are missing |
| Large machines with recipes | Done | All 17, with all 45 parts. Duration, parallel runs and energy as in the original, tested tick by tick with real recipes. Missing: switching off energy sources below them |
| Large boilers, turbines, dynamos, heat exchanger | Partly | All 18, tested tick by tick from coal to a battery box. Seen in the game, but not running. Missing: the tap on the hot tank of the heat exchanger |
| Large tanks, large crucibles | Partly | All 25 tanks and 8 crucibles, tested tick by tick up to steel in a mold. Seen in the game |
| Fusion reactor, lightning rod, Von da Graagg generator | Done | Tested tick by tick, the reactor with all 18 recipes, start light and electricity. Reactor and generator were seen in the game, but not running |
| Bedrock drill | Partly | Tested on a bedrock ore in a generated chunk. Prismarine rocks and rubble of deepslate ores are missing |
| Logistics core | Done | With its network: wire, ten buses, four displays, the logistics tank and mass storage. The order of moves is that of the original. In 40 random networks nothing was lost or doubled |
| Covers | Done | All, tested tick by tick |
| Recipes that only large machines have | Partly | Distillation tower all 8, cryo distillation tower all 3, fusion reactor all 18, coke oven 48 of 124, implosion compressor 268 of 1,072 |
| Canning machine, injector, electrolyzer | Partly | All 15, which take electricity directly. Canning machine 2,535 of 3,609, injector 80 of 638, electrolyzer all 290. With laser tubes and battery cells. Seen in the game |
| Hand crank | Done | Turned by players or a villager, with effects, redstone and its recipe |
| Ovens | Partly | All 4 tiers, items only. See below |
| Machines on steam engines | Partly | All 20: crushers, sifters, squeezers, compressors and presses, each tested with a real engine. All crafting recipes match |
| Their recipes | Partly | Compressor 1,444 of 1,472, crusher 11,713 of 12,941, sifter 2,252 of 2,877, squeezer 5,257 of 5,322, press 8,057 of 8,160. No recipe differs, the others wait for their items. See below |
| Machines that turn, cut, roll and bend | Partly | All 32: lathe, buzzsaw, rolling mill, roll bender, roll former, cluster mill, wiremill and sanding machine in four tiers each. Three were tested with a real turbine and axles, one of them around a corner with a gearbox, and one with a crank. All crafting recipes match. Seen in the game |
| Their recipes | Partly | Lathe 2,429 of 2,528, buzzsaw 23,779 of 27,454, rolling mill 2,431 of 2,438, roll bender 939 of 940, roll former all 28, cluster mill all 307, wiremill 452 of 455, sanding machine all 7,637. No recipe differs and nothing else works, the others wait for their items. See below |
| Molds, circuit parts | Partly | Everything that a press takes or makes. See below for those without a recipe |
| Other machines that run on heat | Partly | All 38: roaster, distillery, extruder, smelter, crystallisation crucible, dryer, laminator, catalytic cracker and steam cracker in four tiers each, fermenter and melter. A distillery was tested tick by tick over a burning coal fire, from drum to drum. Seen in the game. See below |
| Machines that shred, wash, mix and weave | Partly | All 28: shredder, centrifuge, mixer, burner mixer, pressure washer, sluice and loom in four tiers each. A mixer was tested tick by tick on a steam turbine and a centrifuge on a crank. All 28 crafting recipes match. Seen in the game. See below |
| Their recipes | Partly | Mixer 63,594 of 64,245, shredder 40,819 of 41,246, centrifuge 1,246 of 1,296, burner mixer all 29, pressure washer 76 of 312, sluice all 4,840, loom 1,306 of 1,334. No recipe differs, the others wait for their items. See below |
| Extruder shapes, selector tags | Partly | All 64 shapes and 25 tags, with names, pictures and recipes. Selector tags work as covers |
| Smelting crucibles | Partly | All 39, with melting, alloys, steel, boiling and meltdowns, tested against the original's formulas. All recipes match. 35 have one, and the other 4 are of stones from other mods. See below |
| Molds | Partly | All 39, and all 549 shapes, which come from the export. Clay molds and how to press a shape into them match as well, except for 8 recipes with tools that do not exist yet. See below |
| Faucets, crossings, basins | Partly | All 39 of each. All recipes match, 35 of each have one, and the other 4 are of stones from other mods. The way to bronze and steel does not need them: a mold next to a crucible is enough. See below |
| Drums and barrels | Partly | All 20 drums, 14 wooden barrels and the plastic canister, with their exported capacities and limits. All 20 recipes for drums match. Wooden barrels are made with glue. See below |
| Taps, funnels, measuring pots | Partly | All 40 capsule cells. All 6 taps, 6 funnels and 4 measuring pots. The ceramic and plastic ones and all measuring pots can be made. See below |
| Fermenting in barrels | Done | All 110 recipes that need nothing but the fluid, from the export. Two more give methane, which a barrel does not make in the original either |
| Other machines and multiblocks | Missing | Of 3,410 visible blocks in `machines.json`, 85 are missing: 23 sensors but for the geiger counter, nozzles, gas cylinders, dynamite, thermos cans, jugs and cups, bathing pots, bowls, juicer, grindstone, sifting table, switches for USB, portals, and things that lie around. Some exist here as other blocks, such as rocks and sap holes |
| Fluid pipes | Partly | All 280, with connections, flow, leaks and heat, tested against the original's rules. 335 of 340 recipes match. How they look has not been checked in the game yet. See below |
| Item pipes, redstone wires | Done | All 126 pipes, 6 redstone wires, laser wire and logistics wire. Items take the same ways as in the original in 7,000 random networks. Seen in the game |
| Chests, safes, drawers, lockers, crafting tables, garbage bins | Done | All 121 chests, 120 safes with 10 keys, and 60 of each other kind. All 552 recipes match and were crafted. Seen in the game |
| Mass storage, bookshelves, bottle crates | Done | All 137 mass storages, 83 bookshelves and 83 crates. Those of wood that only other mods had are left out. All 307 recipes match. Seen in the game |
| Hoppers, pipelines, pumps | Done | All 60 hoppers and 60 queue hoppers, both long distance pipelines with their 5 pipes, and 4 pumps. All 257 recipes, with item pipes, match. Seen in the game |
| Extenders, bridges, filters | Partly | All 12. Universal ones do not pass on molten metal |
| Fluids in the world | Partly | Oils, gas, sea, river, swamp and hot spring water flow, burn and shoot up as in the original. Seen in the game. Bottles of sea and dirty water and wooden buckets are missing |
| Concrete, asphalt, foam, glass, panels, paths, rails, scaffolds, ropes | Done | All of them, foam on pipes and wires as well. The original has no way to dye them in the world but its paint cans, which are missing. Seen in the game |
| Trees and wood | Partly | All 9 trees, 4 dead logs, all planks, slabs and beams, fireproof as well, and 23 panels. 1,362 recipes match. Seen in the game. Clubs, the fire starter and leaves of the seasons are missing |
| World generation | Partly | Rock layers, small ores, nether quartz and large veins match the original block by block in 36 sample chunks, all 192 sample trees and 768 dead logs as well. Bedrock ores, flowers, rocks, sticks, springs, water, ground and trees generate by the original's rules, but with random numbers of their own. See below |
| Food, crops, bumblebees, books | Missing | |

## Known gaps in material items

- Item tooltips (formula, melting point, amount of material)
- Container items, such as the empty glass tube left behind by a filled one
- Beacon payment, furnace burn time and smelting experience
- Rings and chains wearable as baubles; arrows and bullets that can be fired

## Known gaps in ore blocks

- Ores in mud and prismarine
- Burning: ores of flammable materials do not catch fire
- Exploding: explosive ores have no blast resistance, but do not explode themselves. Alkali metal ores do not react with water
- Tooltips (gravity, blast resistance), and what the magnifying glass and prospector tools say
- An ore that was renamed in an anvil loses its name when placed
- Mining level 5 and above (adamantium, adamantine and vibranium ores) needs a hard hammer that is good enough. Pickaxes for it do not exist yet

## Known gaps in rocks

- Ores in prismarine, for which 986 crusher and 617 sifter recipes wait
- Vanilla's moss stands in for that of other mods
- 13 vanilla recipes are replaced, so that they accept these rocks

## Known gaps in world generation

What the original generates by default, according to `reference/worldgen.json`:

| Dimension | Ported | Missing |
|---|---|---|
| Overworld | Rock layers with their ores, 37 kinds of small ore, 33 bedrock ores with trails, flowers and rocks, coltan, seven springs of oil, gas, water and lava, water of oceans, rivers and swamps, black sand, turf, clay pits, all trees, dead logs, glowtus, sticks, rocks on the ground | Bushes, hives, dungeons, streets and the centre of the world |
| Nether | Nether quartz, 19 kinds of small ore, 40 bedrock ores, red clay, crystals, lava springs, rocks on the ground | Hives |
| End | 32 kinds of small ore, 5 kinds of large vein, rocks on the ground | Hives |

- **The bottom of the world:** bedrock ores and springs count from the bottom of the original's world. They lie in the real bedrock, at y -64, and in the nether at y 0. The ore has a mound of slate ores on it, and trails of small ore lead up to sea level. They wander sideways less often than in the original, because the way is twice as long: as many arrive, about 69 %. Nothing else generates below y 1
- **Water** of oceans, rivers and swamps is not vanilla's. It never freezes, though ice that generates stays. A vanilla bucket only takes that of rivers. Vanilla classes that ask for exactly their own water were changed with a mixin (18 of them). Dripleaf, dripstone and other mods are not covered

- The overworld has **no large veins** by default, because the original replaces them with the layers. Its 31 veins are in the data and tested, but the setting that turns the layers off (`stonelayers`) does not exist, and neither does any other setting for world generation
- Vanilla lava lakes, which the original turns off
- Villages of the original are built from this mod's bricks. Here their cobblestone becomes the cobblestone of the layer at that height, as in all other structures
- Ores in blackstone, basalt, tuff, soul sand and other vanilla blocks without ore blocks. Small ores that would land there are left out
- Dimensions of other mods

## Known gaps in the hard hammer

- Enchantments that some materials give their tools (a steel hammer has Sharpness II). `materials.json` does not contain them
- Blocking with right click, prospecting, the death message, and the sound when used in a crafting grid
- Obsidian, netherrack, end stone and nether bricks of other mods are not smashed. The original accepts anything registered under those names
- Special cases for other mods and dimensions

## Known gaps in the other tools

- Enchantments from the material, death messages and crafting sounds, as for the hammer
- All other tools, among them spade, club, small bending cylinder, guns and pocket tools
- **Wrench:** turning vanilla blocks such as pistons, chests and furnaces, taking them and workbenches apart, and the grid drawn on blocks that shows where to click. Vanilla pistons, redstone lamps, hoppers, dispensers and droppers can be mined with it
- **Screwdriver, file, chisel, hand drill, knife and wire cutter:** using them on blocks, except for electric engines (screwdriver) and wires (wire cutter). The wire cutter does not disarm tripwires
- **Soft hammer:** turning vanilla blocks and switching lamps and rails, blocking with right click. It works on barrels, molds and faucets
- **Magnifying glass:** it reads anvils, ovens, molds, barrels and measuring pots, which is everything that answers it in the original so far. Burning boxes, crucibles and basins do not. Its lens is filed out of a glass pane, or comes from a lathe or sanding machine
- **Shovel, pickaxe, axe and saw:** placing torches, saplings and workbenches from the inventory, plugging leaks, and making beams out of logs. The shovel does not scoop ashes yet
- **Axe:** the fast decay of leaves around a felled trunk, and sticks from dead bushes
- **Sword and knife:** grass from tall grass and sticks from dead bushes, and blocking
- What tools can mine follows the block tags of today where the original asked for the "material" of a block

## Known gaps in crafting

- 520 recipes for the things above need items that do not exist yet, nearly all of them blocks of stone, which gears can be made of. 8 are taps and funnels, which take a small bending cylinder
- 9 sticks from petrified rocks, flint arrow heads
- The heads of tools that do not exist yet, such as spades, plows and double axes. A sanding machine sharpens them, but the recipes with a file are missing
- An ingot of coal, charcoal, lignite, one of their cokes, anthracite, prismane, lonsdaleite or netherized diamond does not turn into a gem in the grid (10 recipes)
- Making sticks from two planks gives the 4 sticks of vanilla, not 2 of the kind of wood
- Woods that are newer than 1.7.10 have none of the recipes for planks and logs

Recipes that exist, but cannot be used in survival yet. `SurvivalRouteTest` works this out from the ores that generate, with real crucibles and molds:

| Result | What is missing |
|---|---|
| Everything of titanium, and burning boxes of tantalum hafnium carbide | The metals, which need later machines |
| Engines of ironwood and fiery steel | The metals of other mods |
| All buzzsaws but the one of bronze | A blade of cobalt brass, which takes aluminium |
| Lenses of diamond and other gems | Gem plates, which take a buzzsaw of steel or a large gem. Those of glass are easy |
| Smelters but the one of steel | Crucibles of carbon |
| Boilers and engines of tungsten and tungstensteel | Not checked again since tungsten is within reach |
| The distillery of invar | Kanthal |

What can be made in survival of everything that turns: the turbines of bronze, brass, invar, chromium and steel, all axles of bronze, brass, arsenic copper, arsenic bronze, steel and iridium, and the crank. Rotors are made by hand from curved plates, a ring and screws, and gears from plates and rods or in a mold. **Gearboxes, transformers and rotation engines also take a bottle of oil**, which `SurvivalRouteTest` adds by hand. Seed oil comes from a squeezer. Those of steel and better need real lubricant, which a mixer makes of redstone and seed oil, so they are within reach as well.

**Electricity is within reach.** `ElectricAgeRouteTest` plays from ores and a rubber tree to circuits of every kind, batteries, and machines for all voltages up to IV. The first magnetic rods are made by hand. A bath galvanizes the steel. An LV dynamo gives only 22 V at its normal speed, too little for a magnet to drive a polarizer, so either turn it faster, as with a turbine of steel, or put a battery box right next to the magnet, which gives 32 V. A single cable in between already loses too much. The same goes for lasers.

**So is everything above IV.** Air vents in the three dimensions feed a cryo distillation tower, which gives neon, krypton and xenon. With lasers of these, a nanoscale fabricator makes graphene. `ElectricAgeRouteTest` plays this from the first ore, and builds all 17 large machines with recipes on the way.

**Tungsten opens the next age.** It comes out of ores in sluices and centrifuges, a crucible turns it into tungstensteel, and with that nearly all machines of tungstensteel and tungsten carbide are within reach. `SurvivalRouteTest.spinningMachinesLeadFurther` has the exact list. Titanium is the metal that still needs later machines.

### The way to the first oven

`OreToSteelTest` plays these steps in the world, with a real burning box.

1. **Clay:** a rolling pin (planks, sticks and a knife) and a knife shape clay into a crucible and a mold. A furnace fires them. Stone ones need a hammer and a chisel instead.
2. **Bronze:** three copper and one tin mix at 1357 K. A ceramic crucible stands 2500 K. A stone one melts at 1375 K, so it leaves just 18 K to spare.
3. **Invar:** two wrought iron and one nickel mix at 1916 K. An Invar oven needs nothing else, so it is the first one within reach.
4. **Steam:** a boiler on a second burning box, filled with water. After about four minutes it is half full of steam and gives it off upwards. A pipe leads the steam into the back of a steam engine, whose front touches the crucible. A lead boiler, a bronze engine and brick burning boxes are enough. The pipe is needed because a boiler gives steam only upwards and an engine takes it only from behind.
5. **Steel:** wrought iron and the air from the engine, at 2046 K.
6. **Dense plates:** a bronze compressor on an engine presses nine plates into one. That leads to dense burning boxes, strong boilers and strong engines.
7. **More metal:** a bronze crusher gets two pieces of crushed ore where a hammer gets one, and the dust of the stone.
8. **Steel oven:** its casing takes eight steel. Without an engine it is only possible by melting loot. As in the original, a saddle holds two units of steel and chain mail holds one to two.

## Known gaps in anvils

- Items lie flat on the anvil. The original shows little ingots, plates and gems
- The recipe viewer symbol on the foot, and opening the recipe viewer by clicking there
- Blackstone, black granite and red granite anvils have no recipe, because their stone blocks are missing. The original had none for blackstone either without other mods

## Known gaps in mortars

These recipes wait for their items. `MortarRecipesTest` counts them:

| Recipes | What is missing |
|---:|---|
| 320 | Bumblebees, which give paper |
| 70 | Food and crops of the original, such as berries, sausages and grain |
| 55 | Its flowers, leaves, saplings and lily pads |
| 31 | Its books |
| 30 | Other small things, nearly all made of paper |
| 8 | The plant remains or grass that apples, carrots, melon slices, pumpkins, wheat and vanilla leaves and saplings give |
| 5 | Its clay in the ground |
| 10 | Bars of meat, fish, tofu, chocolate and soylent green, and its planks |

- The symbol in one corner of the rim that opens the recipe viewer. Clicks there do nothing, as they do for the server in the original
- Paint
- The ceramic bowl is an item that cannot be placed. In the original it mixes things, which needs the recipes of the Mixer
- Clay bowls from the original's other five kinds of clay

The original has no recipe that uses a mortar as a tool in a crafting grid. It only has a name for one.

## Known gaps in burning boxes and ovens

- **Tools:** shovel (scooping ashes safely), screwdriver (input and output modes), monkey wrench (switching automatic input and output) and soft hammer (reset). A magnifying glass reads the modes of ovens, which are always the ones they start out with. A fire extinguisher only needs the item ability `GTItemAbilities.EXTINGUISH`
- **Taps on machines** only empty the output tanks. In the original they take from the input tanks as well if the outputs are empty
- **Fluids in ovens:** cooking oil, which gives one more piece of meat, and liquid experience. The two fluid slots of the screen are empty pictures
- **Fuel:** material items do not burn yet, because they have no burn time. Raw ore will then need the ore multipliers in its ashes. Wooden items newer than 1.7.10 leave no ashes unless a tag covers them
- Settings for machines that break or explode from too much energy (off by default in the original), and all damage by rain, water, fire and thunder
- Paint, custom names, tooltips, protective suits against heat
- Contents destroyed by explosions; normal drops apply instead
- The 30% chance of flint and steel applies to burning boxes and burner mixers only, not to fire in general

The brick burning box accepts flint and steel or a fire charge. The original also takes matches, lighters and similar items.

## Known gaps in machines on steam engines

These recipes wait for their items. `PushMachineRecipesTest` counts them:

| Machine | Recipes | What is missing |
|---|---:|---|
| Compressor | 321 | Storage blocks of plates |
| | 25 | Food such as raw meat, balls of clay in other colours and bundles of grass |
| | 3 | Bales of grass, and wood pellets, which become planks |
| Crusher | 986 | Ores in both kinds of prismarine |
| | 493 | Storage blocks of raw ore |
| | 227 | The other shapes of the original's rocks |
| | 15 | Crystal ores and the three modules that generate stone |
| Sifter | 617 | Ores in mud |
| | 8 | The original's turf, its clay in the ground and mineral sands, soul sand and coarse dirt (balls of clay) |
| Squeezer | 53 | Food and crops, and the remains of fruit, vegetables and plants that vanilla ones leave |
| | 17 | The original's flowers, rubber leaves and saplings |
| Press | 77 | Storage blocks of dust, for explosives and redstone lamps |
| | 48 | Dynamite and boomsticks |
| | 7 | Dough and what is shaped from it, so food molds have no use yet |

- **Tools:** see burning boxes and ovens above, the same ones are missing
- Electrodes are only useful with the mod Forestry, as in the original. They have recipes, but are not in the creative tab
- The original accepts every ore block from automation, even the few that a crusher has no recipe for

## Known gaps in machines that turn, cut, roll and bend

These recipes wait for their items. `FormingMachineRecipesTest` counts them:

| Machine | Recipes | What is missing |
|---|---:|---|
| Lathe | 100 | Logs, beams and planks |
| | 710 | Logs, beams, planks, saplings, and the plank that wooden things of vanilla are cut into |
| | 20 | The modules, and bagged saplings |
| | 5 | The double slab of vanilla, which has no item any more |
| Rolling mill | 7 | Balls of clay in other colours, and dough |
| Roll bender | 1 | Empty food cans |
| Wiremill | 3 | Wires for redstone |

- **Tools and fuel** are the same as for ovens
- **The grindstone**, a block that does the same as a sanding machine by hand
- Too much speed is wasted with a noise and destroys nothing, as with the settings the original comes with. The one that lets machines explode is missing, as for ovens

## Known gaps in joining and splitting pieces

`PieceRecipeTest` counts what waits for items: 26,866 for ores in grounds that do not exist here, 7,966 for storage blocks, 45 for wires that carry redstone. Another 2,095 are for planks and for forms that a material only has on one side, which the export lists as well.

- The game only knows one recipe for all of them. Recipe viewers show nothing until they are given `PieceRules.examples()`, see ARCHITECTURE.md
- **Crafters:** they also look at the place of a single piece, but remember the last ten kinds of contents without it. If a piece gave nothing in one place, a crafter goes on giving nothing until it has forgotten that, also when the piece lies in a better one
- The tooltip that tells how many pieces can be joined or split, and with which numbers

## Known gaps in the other machines that run on heat

These recipes wait for their items. `HeatMachineRecipesTest` and `ExtruderRecipesTest` count them, and they appear by themselves once the items exist:

| What is missing | Recipes |
|---|---|
| Blocks for storage, of ingots, gems, plates and dust | 25,563 extruder, 780 smelter, 640 fermenter, 212 melter, 8 roaster |
| Wires for redstone | 286 extruder, 6 laminator, and some of the 869 smelter and 209 melter ones for machines, wires and bushes |
| Capsule-cell-containers and other small parts | 3,074 extruder |
| Food, among it bars of meat and chocolate | 1,102 fermenter, 144 and 96 extruder, 13 dryer |
| Bales, flowers and other plants | 2,240 fermenter, 21 dryer |
| Wood: logs, beams and planks | 208 laminator, 74 dryer, 74 fermenter |

- Pressing a glass pane into a glass pane, which the original can do in an extruder, is left out on purpose
- If the second of three results is missing in the original, as in 16 recipes of the steam cracker, it leaves that slot empty. Here the third result moves up
- Recipes with exported lists want items without a custom name. The original does not care about names there
- **Tools and fuel** are the same as for ovens
- Copper blocks and ingots, iron nuggets and netherite ingots of vanilla can be melted, although they did not exist in the original

## Known gaps in machines that shred, wash, mix and weave

These recipes wait for their items. `SpinningMachineRecipesTest` counts them, and they appear by themselves once the items exist:

| Machine | Recipes | What is missing |
|---|---:|---|
| Mixer | 4492 | Storage blocks of dust, nearly all of them for concrete |
| | 285 | Compounds of bronze and brass, which a furnace smelts into nuggets, and wood pellets |
| | 254 | Food, among it dough, ice cream and balls of clay in other colours |
| | 117 | Coloured glass and asphalt |
| | 5 | The original's clay in the ground |
| Shredder | 1391 | Storage blocks, and the blocks of dust that stone becomes |
| | 227 | The other shapes of the original's rocks |
| | 77 | Food and the remains of plants |
| | 71 | The original's flowers, leaves and saplings, and what vanilla ones leave |
| | 40 | Machines, wires and bushes |
| | 12 | Clay in the ground, three small things and wood |
| Loom | 23 | Ropes |
| | 5 | Slime balls in other colours and grass |
| Pressure washer | 168 | Logs, whose bark comes off |
| Centrifuge | 25 | Combs, eggs and other food |
| | 18 | Storage blocks |
| | 6 | Mineral sands, and oil sand in mud and prismarine |

- **Shredding things:** tools, armour, machines and everything else whose materials are known can be shredded. The original works this out in a class of its own, and the export does not contain these recipes. The rule follows the original's code, but only six results were checked by hand
- **Tools and covers** are the same as for ovens
- Mixing bowls, which use the recipes of a mixer without a machine

### How a mixer decides

The dust of concrete makes wet concrete with water, and construction foam with water, sand and clay. The dust of red rock makes red clay or red foam, but the clay does not exist yet. The original decides like this, and never looks at amounts:

1. A machine stays with the recipe it found last, for as long as there is some of each ingredient.
2. Otherwise it stays with the last recipe of **any** mixer in the game, under the same condition.
3. Otherwise it goes through the slots in order, and then the tanks. The first thing in them that is part of a recipe decides.
4. If there are several recipes for that thing, the order of a hash set decides, which is different in every launch.

If there is too little for that recipe it waits, even if there is enough for another one. `ClashingRecipes` does the same, except for the second and the fourth step, see the differences below.

## Known gaps in steam boilers and engines

- Wither, ender dragon and other bosses are immune to the original's explosions
- Paint, custom names and protective suits against heat
- Tooltips leave out the lines about tools that do not exist yet and about Redstone Flux
- The original blocks all light with an engine. Here light passes through its cage

An engine has no moving parts and no sound while it runs, as in the original. Its core changes its colour with the temperature. Neither machine keeps anything when it is picked up.

## Known gaps in everything that turns

`SteamToRotationTest` builds this and lets it run: a boiler on a burning box, a pipe on top of the boiler that leads into the back of a turbine, two axles from its front to a gearbox, and two more from there up to a rotation engine next to a crucible.

- **Crafting:** the huge wooden axle takes creosote in a container that does not exist yet
- **Tools:** tachometer (what goes through an axle or gearbox, and which sides are inputs). The numbers for a tachometer are there, see `energyLastTick`
- Paint and custom names
- An axle does not reach further when the neighbour is smaller than a block
- The grid that shows where to click with a wrench is not drawn, but the areas work
- The bottles of oil cannot be drunk and are no ingredient for food. Lubricant and oil in other containers, such as cells, buckets of wood and cans, are missing

As in the original, **a turbine gives nothing at all if it gets more than about twice its recommended steam**, and an axle that turns too fast comes off as an item even if nothing is attached to it. Nothing that turns hurts or catches creatures. Only a turbine that points up turns whoever stands on it.

## Known gaps in baths, rubber and circuits

- **Baths:** stairs of treated wood. "Polished planks" only exist with another mod. Painted machines and pipes. Large vats, bathing pots and their tables
- Recipes that a bath or a canning machine decides at runtime are not listed anywhere, so a recipe viewer cannot show them. Leather takes the colours of today's dyes, which differ slightly from those of 1.7.10
- **Hot ingots** cannot be polarized, galvanized or frozen. In the original that only works after a recipe viewer has listed all recipes
- **Rubber trees:** fireproof wood, clubs, bookshelves, crates and panels of it. Beams leave no ashes. As in the original, they only start on ground between heights 61 and 138, and replace whatever is not a full opaque block
- **Lasers:** boards and chipsets for BuildCraft are left out

## Known gaps in everything electric

`CoalToElectricityTest` builds this and lets it run: a dense bronze burning box, a strong bronze boiler on it, a pipe on top that leads into the back of an invar turbine, an axle from its front into the back of a dynamo, a cable from the front of that into any side but the front of a battery box, and cables from the front of the box to a heater under an oven.

- Food, spray cans and bottles of the original in canning machines, and glass in injectors
- **Tools:** electrometer (what goes through a wire). The numbers are there, see `WireBlockEntity.powerLastTick`. The grid that shows where to click is not drawn, but the areas work
- Armour that runs on batteries
- Paint and protective suits against electricity
- Settings for machines that break or explode from too much energy (off by default in the original), and all damage by rain, water, fire and thunder
- Charging batteries that belong to other mods
- An arm of a wire does not reach further when the neighbour is smaller than a block

As in the original, **too much current burns a wire without leaving anything behind**: 16 overloads are enough, and one is forgiven every 512 ticks. Too much voltage does the same. A turbine with plenty of steam can turn a dynamo up to twice as fast as recommended, so a dynamo for 22 V can give 44 V, which burns tin (32 V) but not lead (64 V). An LV dynamo does nothing below 16 RU, which a bronze turbine does not reach once anything is lost. In a loop only the way that current tries first is used: down, up, north, south, west, east.

Every machine of a single block that the original has for recipes is here. What they still lack:

- **Autocrafters:** plans from a USB switch next to the machine. The tips of robot arms never wear out in them, once they exist they belong into the tag `gregtech:autocrafter_endless`
- **Blueprints:** nothing can draw the first one, because that takes the advanced crafting table
- **Printers:** binding printed pages, material dictionaries, USB cables.
- **Unboxinators:** crates and loot

**Forge Energy:** the original could convert to Redstone Flux by a setting that is off by default (`EMIT_EU_AS_RF`, 4 RF for 1 EU). An adapter would sit where a wire hands current to a machine, in `WireBlockEntity.consumerAt`, together with `WireBlock.canConnectTo`, and in `EnergyNeighbours.get` for machines without a wire in between. It has to choose the packet size itself, because Forge Energy has none.

## Known gaps in crucibles, molds, faucets, crossings and basins

- **Tools:** pincers (taking hot pieces out safely)
- Faucets do not fill the mixing bowl and the bathing pot, because those do not exist
- Cooling with cold energy, and heat from magic
- Tools and blocks of other mods, and most items newer than 1.7.10, contain nothing that is known. Like unknown items in the original they are **destroyed**. Copper, raw metals, iron nuggets and netherite ingots of vanilla are known, see `ItemContents`
- Protective suits, paint, custom names, damage by explosions to the contents
- The original's own joke about what is left of its author

## Known gaps in fluid pipes

- **Recipes:** pipes of treated wood, plastic, rubber and carbon only come from machines, except for bundles. All recipes of machines are missing, such as extruding and welding pipes
- **Tools:** thermometer and magnifying glass on pipes (listing what is in the whole network). The grid that shows where to click with a wrench is not drawn, but the areas work
- Paint and custom names
- Protective suits against heat, frost, acid and poison
- Pipes in front of a machine do not block clicks on it
- An arm does not reach further when the neighbour is smaller than a block, except for other pipes
- Small bending cylinders. No pipe needs one

## Known gaps in barrels, taps, funnels and measuring pots

As in the original, **a bucket does nothing on a barrel**. A funnel fills it and a tap empties it, and both can be made of clay.

- **Crafting:** a small bending cylinder for taps and funnels of metal. The plastic canister has no recipe in the original either, it comes from machines
- **Nozzles** for gas, in both kinds. Until there are cells for them, nothing a hand can hold takes gas, except for a drum
- **Taps:** liquid experience, sandwiches, and items that throw a whole tank away
- Other containers of the original: cells, gas cylinders, thermos cans, jug, cup, all bottles but those with mercury, lubricant and cooking oils, plant and bathing pots, juicer and mixing bowl
- Milk and other food in a barrel goes bad on its own in the original, but only together with certain other mods
- Paint
- Drinking the mercury bottle, which is not a good idea

## Known gaps in the fluid display

- Tooltip lines about materials, density, luminosity, viscosity, fuel value and hazards
- Filling tanks by right-clicking them in creative mode, and the creative tab that lists every fluid

## Known gaps in smelting

- 308 recipes need items that do not exist yet: shapes of stone, dust blocks, food, other ceramics and tools
- Recipes that vanilla has as well keep vanilla's experience, where the original often gives none

## Deliberate differences

Only internals may differ. Anything a player could notice belongs in this list.

- Item ids are new (`gregtech:plate/bronze` instead of `gt.meta.plate:8610`). Worlds from 1.7.10 cannot be converted.
- Every ore is a block of its own, without a block entity. Pistons still cannot move ores, as in the original.
- The `OreBlocks` setting, which shows the ores of every ground in creative tabs, is missing. Its default (stone only) applies.
- Mining level 4 is netherite, a material that 1.7.10 did not have. Higher levels have the tags `gregtech:needs_level_5_tool` and so on, and no vanilla tool can mine them.
- Falling ores also break through what vanilla sand breaks through today, such as tall grass, and shed dust particles.
- **No ores but those in bedrock generate below y 1.** Worlds of the original ended at y 0, so its heights apply unchanged and the deepslate below stays plain. It has no ores at all, because the vanilla ones are gone too. `StoneLayerGenerator.LOWEST_Y` holds this rule. From y 1 up, the layers also replace deepslate.
- Vanilla ores that are newer than the original are turned off with the others: copper, nether gold and the large copper and iron veins. Ancient debris stays, and the original's own is left out, as it does when another mod adds the real one.
- The blobs of granite, diorite and andesite in vanilla stone are turned off. They are newer than the original and would take up about a quarter of the ground, and with it the ores. There are layers of these rocks instead. The data pack tag `gregtech:replaced_vanilla_features` lists all features that are turned off.
- New biomes count as the old ones they are most like when an ore is limited to certain biomes. `OldBiomes` has the list.
- Which small gem turns up between two layers depends on the world seed. In the original it is different every time.
- Small ores have the tags `c:small_ores/...` and not `c:ores/...`, so that recipes of other mods do not treat them as full ores.
- Amount conversions that would overflow stop with an error instead of giving a wrong number.
- Vanilla copper ingots and raw copper count as copper in crafting recipes, because they share a tag. Anvils do not know them.
- Machine casings need a pickaxe of their mining level, where the original only asked that of its own tools.
- Shaped crafting recipes also work mirrored, as always in current Minecraft. The original only allowed that for some. Food molds and selector tags do not, because the side of the tool decides what they become.
- Vanilla items that are newer than 1.7.10, such as mutton, have no recipe in mortars.
- The clay bowl is in the creative tab of the ceramic bowl, because the tab it belongs to does not exist yet.
- A tool that breaks while hitting a creature breaks at once, not on the next use.
- Hammers smash only blocks that 1.7.10 had. Newer ones, such as red sandstone, tinted glass, blue ice and vanilla's andesite, are harvested normally. So are mushroom stems, because one block replaced the brown and the red one, which gave different mushrooms.
- Attacks have the short cooldown of an empty hand, because current Minecraft has no attacks without one.
- The steel, black steel, blue steel, red steel and tungsten anvils are named after that material, not after the group of similar ones. Both look and work the same.
- **Mixers, centrifuges and looms do not know what other machines of their kind did last.** In the original, one that has just been built continues with the last recipe of any other in the game, which looks like a side effect of a cache.
- If a mixer has concrete dust in its first slot and sand and clay in others, the original makes concrete or foam depending on the launch. Here it makes foam, because concrete can be had by leaving out the rest.
- With the Polymorph mod installed, a button in ovens and all similar machines chooses between recipes that use the same item. A chosen recipe also waits when it runs out of something. Without it, the first recipe wins as before. Polymorph can only show results as items, and recipes with the same main result as one option.
- Fuel values are those of the current Minecraft version.
- Temperatures of the surroundings follow the biomes of today, with the height rules of 1.7.10. Its slight random variation high up in the mountains is missing, which is less than one Kelvin.
- Creatures that are newer than 1.7.10 leave nothing in a crucible. Cats and all kinds of skeletons, zombies, horses and spiders count as the old ones.
- A shovel takes as much out of a crucible as fits into the inventory. The original takes nothing if not all of it fits.
- Taps and funnels work on everything with a fluid capability, also of other mods. In the original only some of its own blocks allow it.
- Several barrels in one stack cannot be filled in the inventory. In the original all of them get the fluid that only one was given.
- A soft hammer opens an empty barrel that was sealed. In the original it stays closed for good.
- Containers that a player uses in creative mode stay as they are, as with vanilla buckets.
- Rivers are the only water that never runs dry under a measuring pot. The original also counts the lakes of other mods.
- A crossing passes redstone on at once. The original also checks again every 50 ticks.
- A tool without materials, as in the creative tab, always looks like steel. The original shows a magnifying glass of glass and a soft hammer of rubber.
- Molds of stone, nether brick and ceramics, and some materials in a mold or crucible, such as iron, gold and water, have GregTech's own texture. The original copies the one of the vanilla block.
- Exploding boilers explode at once and not one tick later, from the middle of the block and not from its corner.
- Silicon ore in sand and gravel gives its dust in the first three slots of a sifter. In the original the first two stay empty.
- An engine checks its temperature every 20 ticks of its own, not in the same tick as all other engines.
- Pipes, like the original's, do not give anything to someone who takes out "any fluid" without naming it. Some pumps of other mods do that.
- Pipes fill cauldrons with water only, by thirds as in 1.7.10. They do not connect to cauldrons of lava or powder snow.
- All kinds of skeletons are immune to acid, not only the two of 1.7.10.
- A magic fluid that eats through a pipe leaves nothing behind. In the original, that is flux if Thaumcraft is installed.
- Pipes and axles in chunks at the edge of the loaded area stand still, like all machines in current Minecraft.
- **Recipes of vanilla come before the rules for pieces** if both fit. Two ingots of iron or gold side by side make a pressure plate, six make bars or copper trapdoors, and bone meal makes white dye. The original had taken these out, or they are newer. Lying differently, the ingots become billets as in the original. Bone meal cannot be split in the grid at all.
- An iron ingot becomes GregTech's iron nuggets, and each of those can be turned into vanilla's, which 1.7.10 did not have. The recipes of vanilla that turn a gold ingot into nuggets, and blocks of iron, gold and redstone into nine pieces, are replaced by the rules. They give the same, but only in some places of the grid.
- Wires do not tick. They notice by themselves that a new tick has begun, and burn in the tick after the last overload. In chunks at the edge of the loaded area they still conduct, but what they lead to stands still.
- Without IndustrialCraft the original's electric shocks count as heat, with the same message. Here they are a damage type of their own, `gregtech:electricity`.
- Energium crystals glow in nine steps instead of 128.
- The full energy buffer of a machine never accepts a negative number of packets, which the original does in rare cases.
