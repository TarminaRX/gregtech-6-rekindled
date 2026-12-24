# Contracts: polarizer, bath, rubber and circuits

Six agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge.

## Rules for everybody

1. **Only touch files you own.** You may create new files if their names start with your area. If you need a change anywhere else, do not make it: describe it under "Requests" in your report, with the exact lines.
2. **Hook files** may get single added lines from the owners named below, and nothing else: `GregTech.java`, `OldItems.java`, `GeneratedPacks.java`, `GregTechClient.java`, `build.gradle` (list of recipe files).
3. **Nobody edits** `docs/PARITY.md`, `docs/ARCHITECTURE.md`, `README.md`, this file, `reference/`, or an existing test. Report what they should say instead: PARITY rows, and the new number for each existing test that fails only because a count grew. The integrator does the rest. A failing existing test for any other reason is a bug of yours.
4. **The original is the truth.** Read its source in the main checkout: `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`. It is not in your worktree. Never write there. Port rules as rules (see "Rules first, then the export" in ARCHITECTURE.md), and compare recipes in both directions with `RecipeComparison`.
5. **Say what is missing.** Never fake an item to make a number go up. Count recipes that wait for items by group, as the other tests do.
6. **Gradle only through** `SLOT ./gradlew ...`, where SLOT is the script named in your task. It lets two builds run at once, because the computer has 16 GB. Always pass `-Ptest_processes=1`, run only your own tests with `--tests` while working, and the full suite once at the end. Never run the client or a server, never touch an `eula.txt`, and never copy a `.gradle` folder.
7. Commit on your branch with clear messages. Do not merge, rebase or push.

## Names that others rely on

Do not change these. Use them even if the other side is not merged yet, and count the recipes as waiting.

| What | Name | Provided by |
|---|---|---|
| Circuits | `gregtech:circuit/basic`, `good`, `advanced`, `elite`, `master`, `ultimate`, `magic`, `enderium`, `signalum` | D |
| Tags of circuits | `CircuitTags.atLeast(0..6)` | D creates the tag files |
| Components | `gregtech:component/<kind>/<voltage>`, kinds `motor`, `pump`, `conveyor`, `piston`, `robot_arm`, `field_generator`, `emitter`, `sensor`, voltages `ulv`, `lv`, `mv` ... as `VoltageTier` has them | F |
| Laser tubes | `gregtech:laser_emitter/<gas>`, and `laser_emitter/empty` | E |
| Magnetic rods | existing forms `stick` and `stickLong` of `IronMagnetic`, `SteelMagnetic`, `NeodymiumMagnetic` | A |
| Rubber | existing forms of the material `Rubber`, fluid `latex` | C |

## Who owns what

| | Area | Machines | Files |
|---|---|---|---|
| A | Magnetism | Polarizer, magnetic separator | `PolarizerRecipes`, `MagneticSeparatorRecipes`, `MagnetismCrafting` |
| B | Bath | Bath | `BathRecipes`, `BathCrafting` |
| C | Rubber | Coagulator, autoclave, generifier | `CoagulatorRecipes`, `AutoclaveRecipes`, `GenerifierRecipes`, `RubberCrafting`; new: rubber trees (blocks, growth, generation) |
| D | Circuits | Laser engraver, laser welder | `LaserEngraverRecipes`, `WelderRecipes`, `CircuitCrafting`, `FinishedCircuits`, `CircuitTags`, `TechnologyData` |
| E | Canning | Canning machine, injector, electrolyzer | `CannerRecipes`, `InjectorRecipes`, `ElectrolyzerRecipes`, `CanningCrafting`, `LaserEmitters` |
| F | Components | none | `ElectricComponents`, `ComponentCrafting` |

Hook lines: C in all hook files. D, E and F need none, because `GTTechnology` already collects their lists and `MachineCrafting` calls every crafting class.

Pictures of technological items come from `tools/asset-importer/import_technology_textures.py`, which reads the lists of D, E and F. Run it, but do not change it. It copies other owners' pictures only once their entries exist.

### Where areas meet

- **Crafting recipes of a machine** belong to the owner of the machine. Recipes of lasers (`laser/electric`), solar panels and crystal processor sockets belong to D. Batteries and battery boxes belong to E.
- **Magnetic rods by hand**, an iron rod and four redstone, belong to A.
- **Recipes in machines that exist already** (squeezer, press, centrifuge ...) start to work by themselves once their items exist. Nobody edits those classes. Report the new counts.
- **Soldering circuits** happens in the bath. B owns the recipes, D the items.
- **Treated wood:** B owns baths for the planks and rods that exist. The treated planks as a block belong to nobody yet, so B counts them.
- **Rubber wood:** C ports only the rubber tree, not the other trees, but in a way that others can be added.
- **Time as energy** (`EnergyType.TIME`) is done. If it is wrong, B reports it.
