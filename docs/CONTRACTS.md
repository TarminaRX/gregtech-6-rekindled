# Contracts: the remaining electric machines

Five agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge.

## Rules for everybody

1. **Only touch files you own.** You may create new files. If you need a change anywhere else, describe it under "Requests" in your report, with the exact lines, and put a tested patch (`git diff`) into your scratchpad with its full path.
2. **Nobody edits** `docs/`, `README.md`, `reference/`, `GTMachines.java`, `build.gradle`, `UsbData.java`, or an existing test. Report the new number for each existing test that fails only because a count grew, and the rows for PARITY.md. Any other failing test is a bug of yours.
3. **The original is the truth.** Read it in the main checkout, `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`, which is not in your worktree. Never write there. Port loops as rules (see ARCHITECTURE.md, "Rules first, then the export"), and compare recipes in both directions with `RecipeComparison`.
4. **Never fake an item to make a number go up.** Count what waits, by group. A recipe file must not name an item that does not exist: check at generation time, as `CircuitCrafting` does.
5. **Tests run on the build box:** from your worktree, `"/Users/renz/Documents/Personal Projects/gregtech-port/local/remote.sh" test --tests '*X'`. It takes the Gradle arguments, waits for one of three slots and brings `build/test-results` back. For quick compiling use `./gradlew compileTestJava` on the Mac. Run only your own tests while working and the full suite once at the end. No client, no server, no `eula.txt`, no ssh, and nothing about the box in a commit.
6. Be fast: no polishing beyond the goal, short report. Commit on your branch, do not merge, rebase or push.

## Who owns what

| | Machines | Files |
|---|---|---|
| A | Electric mixer, loom, sifter; slicer, lightning processor | `SlicerRecipes`, `LightningRecipes`, `ElectricMachineCrafting` |
| B | Boxinator, unboxinator, autocrafter | `BoxinatorRecipes`, `UnboxinatorRecipes`, `AutocrafterRecipes`, `BoxingCrafting` |
| C | Nanoscale fabricator, matter fabricator, matter replicator, molecular scanner; quantum energizer (new block) | `NanoFabricatorRecipes`, `MatterFabricatorRecipes`, `ReplicatorRecipes`, `MolecularScannerRecipes`, `FabricatorCrafting`, and for the energizer `ConverterKind`, `GTElectric`, `ElectricAssets`, `ElectricData`, `import_electric_textures.py` |
| D | Freezer, cryo mixer | `FreezerRecipes`, `CryoMixerRecipes`, `ColdCrafting` |
| E | Printer, visual scanner, plantalyzer, bumblelyzer | `PrinterRecipes`, `VisualScannerRecipes`, `PlantalyzerRecipes`, `BumblelyzerRecipes`, `ScannerCrafting` |

All machines are registered with their pictures and screens. `EnergyType.QUANTUM` exists.

## Data on USB sticks

`UsbData` is the only format. The one who writes a kind defines what is in it, as here:

| Kind | Content | Written by | Read by |
|---|---|---|---|
| `MATERIAL` | string `material`, the name in `MaterialCatalog` | C | C, E |
| `BLUEPRINT` | list `grid` with nine entries, each a saved `ItemStack` or an empty compound, and compound `result` | E | B, E |
| `CANVAS` | string `block`, a block state as `NbtUtils.writeBlockState` saves it, under compound `state` | E | E |
| `BOOK`, `MAP` | the item's components as E needs them | E | E |

A machine that reads a stick keeps it (`RecipeInput.kept`) if the original does. Sticks that a machine may read are those of the right tier or better.
