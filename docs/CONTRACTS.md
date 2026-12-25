# Contracts: large machines, second round

Six agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge.

## Rules for everybody

1. **Only touch files you own**, and create new ones. If you need a change elsewhere, describe it under "Requests" and put a tested patch into your scratchpad with its full path. Hook files (`GregTech`, `OldItems`, `GeneratedPacks`, `GregTechClient`) may get single added lines from A and B.
2. **Nobody edits** `docs/`, `README.md`, `reference/`, `Structure`, `PartRole`, or an existing test. Counts in tests grow by themselves now (`Growth`): use `Growth.check` in yours too. The log line `GROWTH` shows new numbers. An existing test that fails is a bug, yours or the test's: say which.
3. **The original is the truth.** Read it in the main checkout, `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`, which is not in your worktree. Never write there. Port loops as rules, compare in both directions.
4. **Never fake an item to make a number go up.** A recipe file must not name an item that does not exist: look items up by their old number with `OldItems.find` at generation time and leave the recipe out if one is missing, as `CircuitCrafting` does. It then appears after the merge.
5. **Run only your own tests, and those of classes you changed. Do not run the full suite.** The integrator does. Use the build box: `"/Users/renz/Documents/Personal Projects/gregtech-port/local/remote.sh" test --tests '*X'`. Compile on the Mac with `./gradlew compileTestJava`. No client, no server, no `eula.txt`, no ssh, nothing about the box in a commit.
6. Be fast: no polishing beyond the goal, short report. Commit early and often on your branch, do not merge, rebase or push.

## Who owns what

| | Area | Files |
|---|---|---|
| B | Storage blocks and crates (still running) | `GTStorageBlocks` and everything new for them, `MaterialItemLookup`, `MaterialAssets`, `MaterialItemTags` |
| F | Covers (still running) | `cover/`, `GTCovers`, `CoverItems`, `CoverCrafting` |
| G | Large machines with recipes. All 17 are registered; G makes the special ones right. Also the system itself | `machine/basic`, `LargeMachineBlock`, `LargeMachineBlockEntity`, and the other classes directly in `machine/multiblock`, `GTMultiblocks` |
| H | Large boilers, steam and gas turbines, dynamos, heat exchanger | `LargePowerMachines`, `machine/multiblock/power/` |
| I | Large tanks and crucibles | `LargeTanks`, `machine/multiblock/tank/`, `machine/melting`, `machine/crucible` |
| J | Fusion reactor, bedrock drill, lightning rod, Von da Graagg generator, logistics core | `SpecialMultiblocks`, `machine/multiblock/special/` |

H, I and J may change classes in `machine/multiblock/process`, each those for their own machines. Pictures come from `import_multiblock_textures.py`: whoever needs more writes an importer of their own.

## Names that others rely on

- Parts 18000 to 18299: `gregtech:wall/<material>`, `dense_wall/<material>`, `large_coil/<material>`, all others `multiblock_part/<name in snake case>`, such as `multiblock_part/heat_transmitter`, `multiblock_part/fire_bricks`.
- Main blocks: `gregtech:multiblock/<name in snake case>`, such as `multiblock/cryo_distillation_tower`. If there are several of different materials, `multiblock/<kind>/<material>`.
- `Structures.of(int mainBlock)` in `machine/multiblock/structure` gives the `Structure` of a main block by its number in the original. C provides it. A writes the three it needs in a class of its own for its tests, and the integrator switches over.
- Storage blocks: `gregtech:storage/<raw, gem, dust, ingot, plate, plate_gem, solid>/<material>`. Crates: `gregtech:crate/<...>/<material>` for 16 pieces and `gregtech:crate_64/<...>/<material>` for 64.

## How to add a large machine that has no recipes

1. Extend `MultiblockMainBlock` and `MultiblockMainBlockEntity`. Forming, building by hand, the magnifying glass and tooltips are done. Write `work()`, which also runs while the machine is incomplete, so ask `formation().isFormed()`.
2. In your registry class: a list of blocks made with `GTMultiblocks.main(number, path, factory)`, a `BlockEntityType` in `GTMultiblocks.BLOCK_ENTITIES`, and the capabilities of the main block itself in `registerCapabilities`.
3. Override `partItems`, `partFluids` or `partEnergy` for what goes through parts, and `givesEnergy` so that wires and axles connect to `ENERGY_OUT` parts. Send energy from `formation().at(right, up, back)`.

- A side of a part counts as the same direction in the world on the main block.
- `MachineBlock` faces horizontally. For up and down, override `facingProperty()` and `getStateForPlacement`.
- Extra conditions go into `isRight`. A structure of variable height needs its own `structure` and `owns`.
- `machine/multiblock/process` has the arithmetic, checked against the original's own code. The class comments say which sides and parts take and give what.
- Test with `MultiblockSite`, which has room for 15 by 15 blocks. `FormationTest` covers every main block by itself.
