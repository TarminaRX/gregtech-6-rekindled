# GregTech 6 Port

An unofficial port of [GregTech 6](https://github.com/GregTech6/gregtech6) from Minecraft 1.7.10 to **NeoForge 1.21.1**.

The goal is 1:1 gameplay: the same materials, recipes, machines, numbers and names. Only the internals are new.

This is an early skeleton. [docs/PARITY.md](docs/PARITY.md) lists what works and what is missing.

## Building

You need Java 21. Gradle comes with the project.

| Command | What it does |
|---|---|
| `./gradlew build` | Compiles, tests and creates the mod jar in `build/libs` |
| `./gradlew test` | Runs all tests, including some on a real Minecraft server |
| `./gradlew runClient` | Starts the game with the mod |

## Finding your way around

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): how the code is organised, and why
- [docs/PARITY.md](docs/PARITY.md): progress against the original
- [docs/ANALYSIS.md](docs/ANALYSIS.md): study of the original mod

## Licence

Code is LGPL-3.0-or-later, like the original by Gregorius Techneticies ([COPYING.LESSER](COPYING.LESSER), [COPYING](COPYING)). The original textures are CC0. This project does not use the GregTech logo.
