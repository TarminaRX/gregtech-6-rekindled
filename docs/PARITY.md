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
