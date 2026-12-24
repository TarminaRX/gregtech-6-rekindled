# GregTech 6.17.07: static analysis for porting

Input: `old_ver/gregtech_1.7.10-6.17.07.jar`
SHA-256: `f3ec5b8de8fe23e2e14f5c25c946231bb3a28eee17e0417615b39bcb01eca6a2`

Everything here comes from reading code. The mod was not run or rebuilt. Counts are text matches in the source, so treat them as sizes, not runtime totals: loops register many more objects than there are lines.

## Work from the source, not the decompile

GregTech 6 is open source, and [GregTech6/gregtech6](https://github.com/GregTech6/gregtech6) has a tag for this exact version.

| Folder (git-ignored) | What it is |
|---|---|
| `old_ver/upstream/` | Original source, tag `v6.17.07`, commit `7ecc3e39`. **Use this one.** |
| `old_ver/decompiled/` | The jar through Vineflower 1.11.1, renamed with MCP stable-12. Use it to cross-check. |

How the two compare:

- 1,228 of the jar's 1,229 top-level classes have a source file. The exception, `BuildInfo`, only appears in the jar and holds the version. The one source file without a class in the jar is `IGregTechTileEntity`.
- 20,382 of 20,384 resources are byte-identical. `mcmod.info` differs, and the manifest is added at packaging.
- All 27,550 class members checked appear by name in their source file.
- String constants match, once enum names and constants imported from Forge and the Thaumcraft compat class are accounted for.

This is strong evidence, not proof that every method body is identical. Proving that needs a rebuild and a bytecode diff.

The decompile has 20 members in 19 files that Vineflower could not recover, and 40 names with no MCP mapping. The source covers all of them.

## Licence

- **Code:** LGPL v3 or later. A port that reuses it must stay LGPL-compatible, keep the notices and publish its source.
- **Assets:** CC0 unless stated otherwise.
- **GregTech logo:** CC BY-NC 4.0. Non-commercial, with attribution.

## Size

About 206,000 lines in 1,229 files. 1,099 of those files import Minecraft, Forge or FML directly.

| Area | Lines | Role |
|---|---:|---|
| `gregtech/tileentity` | 38,976 | Machines, multiblocks, tanks, reactors, tools |
| `gregtech/loaders` | 18,157 | Registration and recipes |
| `gregapi/tileentity` | 17,241 | Base classes, pipes, wires, energy |
| `gregtech/items` | 13,735 | Tools, food, item behaviours |
| `gregapi/data` | 13,225 | Materials, prefixes, constants, recipe maps |
| `gregapi/load` | 9,490 | Tables for unification and other mods' items |
| `gregapi/block` | 9,179 | MultiTileEntity and ore/storage blocks |
| `gregtech/compat` | 7,728 | Other mods |
| `gregapi/util` | 7,111 | Wrappers around Minecraft |
| `gregapi/worldgen` + `gregtech/worldgen` | 12,319 | Ores, stone layers, trees, dungeons |

Content, by static count:

- about 1,070 numeric material IDs in `MT.java`
- about 1,290 literal machine/block IDs, using 231 tile entity classes
- 85 recipe maps in `RM.java` and 9 fuel maps in `FM.java`
- about 5,500 machine recipe calls and 2,050 crafting recipe calls
- 19,697 PNG textures

## How it works

### Startup

Three mods in one jar, plus a coremod:

1. `gregapi/GT_API.java` loads before most mods. It sets up materials, configs, networking and icons.
2. `gregapi/GT_API_Post.java` loads after them.
3. `gregtech/GT6_Main.java` adds the content. PreInit runs `loaders/a` (fluids, tools, items, blocks, ores). Init runs `loaders/b` (machines, books, ore processing, worldgen). Recipes come from `loaders/c`, mostly in PostInit.

Order matters throughout, and comments such as "has to be before Vanilla!" are real constraints. `api/Abstract_Mod.java` adds its own before/after hooks to every phase.

### Materials × prefixes

This is the heart of the mod. `OreDictMaterial` ("Iron") combines with `OreDictPrefix` ("ingot", "plate") to make items, blocks, names and recipes. Amounts are counted in `U` = 648,648,000 units per ingot-equivalent, chosen to divide cleanly. Keep that number: recipe balance depends on it.

Listeners react as OreDictionary names are registered and create recipes on the spot. There are also recipe handlers in `gregapi/recipes/handlers` that add recipes on demand for a prefix.

### MultiTileEntity (MTE)

One block ID covers thousands of machines. The real identity is a number stored in the tile entity (`gt.mte.id`), alongside the registry's own numeric ID (`gt.mte.reg`). The block only supplies material and sound.

Machines inherit through a numbered ladder in `gregapi/tileentity/base`: `01Root`, `02AdjacentTEBuffer`, `03TicksAndSync`, `04MultiTileEntities`, `05Inventories`, `06Covers`, `07Paintable`, `08Directional`, `09FacingSingle`, and so on. Optional behaviour comes from about 120 small `IMTE_*` interfaces.

### Ores and storage blocks

`PrefixBlock` also keeps its material in a tile entity (`PrefixBlockTileEntity`), and only tells clients about blocks that are exposed. **Every ore block carries a tile entity.**

### Energy

`ITileEntityEnergy` moves packets of *size × amount* (volts × amps for electricity), tagged by type. `TD.Energy` defines 20 types, including EU, RU (rotation), KU (piston), HU (heat), CU (cold), LU (light), MU (magnetic), QU, RF and steam. Forge Energy is a single number with no size, so it can only be a bridge at the edges.

### Rendering

Blocks are drawn in code, pass by pass and side by side, with tinted layered icons (`gregapi/render`). There are no block or item model JSON files.

### Worldgen

`GT6WorldGenerator` edits finished chunks. It handles the stone layers, veins on a 3×3 chunk grid, small ores, trees and dungeons, with a separate list for each supported modded dimension.

## What breaks, and how hard it is

| System | Evidence | Difficulty | Modern shape |
|---|---|---|---|
| Rendering | `RenderBlocks`, `Tessellator`, `IIcon` (1,247 uses in 301 files) | **Rewrite** | Baked models, tint sources, generated assets |
| MTE identity | Numeric IDs, one block for all | **Redesign** | One registered block per machine, shared block entity types |
| Ore blocks | Tile entity per ore | **Redesign** | One block per material × stone type, no block entity |
| Worldgen | Edits finished chunks | **Rewrite** | Features and a custom vein placer, driven by data |
| OreDictionary | Used across the material core | **Hard** | Tags, plus an internal material lookup |
| Recipes | Built in code during load | **Hard** | Recipe types; generated at datagen or by a runtime pack |
| Item NBT and damage | 1,131 `NBTTagCompound` uses in 217 files | **Hard** | Data components, one item per variant |
| Fluids | 2,405 matches in 192 files | Medium | Fluid handler capabilities |
| Networking | 32 packet classes in `network/packets` | Medium | Payloads with stream codecs |
| GUIs | `gregapi/gui`, 15 files | Medium | Menus and screens |
| Client/server split | 57 files import client classes, 34 of them outside obvious client code | Medium | Separate client source set |
| `null` for empty stacks | 1,731 `== null` checks in total, not all of them stacks | Medium, error-prone | `ItemStack.EMPTY` |
| Coremod | 15 transformers | Mostly drop | 7 patch vanilla (rebuild as mixins if still needed), 8 patch old mods |
| Mod compat | `gregtech/compat`, 62 files | Drop at first | Re-add mod by mod |

### Good news

Much of the Minecraft contact already goes through helpers: `ST` (stacks, 19,263 uses), `FL` (fluids, 6,699), `UT` (5,610) and `WD` (world, 1,725). Reimplement those and a lot of machine and recipe code can move with modest edits.

The data carries over best: material properties, recipe numbers, machine stats, CC0 textures.

### Traps

- **Old worlds will not carry over.** Saves use numeric IDs and tile-entity ores. Plan for new worlds only.
- **Registries freeze early now.** 1.7.10 code keeps adding things late in loading. Materials must be final before blocks and items register.
- **Combination blow-up.** Materials × prefixes × stone types can reach tens of thousands of registry entries. Generate only valid combinations.
- **Global state.** `CS.java` holds mutable statics such as `SERVER_TIME` and `GENERATING_SPECIAL`. Modern worldgen is multithreaded, so shared flags there will cause bugs.
- **Names built in code.** `LH.add` registers English text at runtime, and there is no GregTech `.lang` file. Export these to language files.
- **File names.** Modern resource paths must be lowercase. Textures need a rename pass and the new folder layout.

## Suggested order

Do not upgrade version by version. Start a clean project on the target version and move systems across.

1. **Project skeleton**, plus a unit-tested, Minecraft-free material core (`U`, materials, prefixes).
2. **Items and storage blocks** from materials: tags, tints, generated models, language file.
3. **One full vertical slice:** ore → crushed → dust → ingot, with one burning box, one machine and one recipe map.
4. **Energy and transport:** HU, RU and KU, then EU wires, then pipes.
5. **Bulk machines and recipes**, moved with scripts where the pattern is regular.
6. **Multiblocks, covers and tools.**
7. **Worldgen**, then compat.

Step 3 decides whether the design holds up. Do it before moving anything in bulk.

## Open decisions

- Target Minecraft version and loader.
- Faithful port, or a redesign where modern Minecraft suggests one?
- First-release scope. The early game through steam is a sensible cut.
