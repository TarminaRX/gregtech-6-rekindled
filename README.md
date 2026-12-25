# GregTech 6: Rekindled

**The 1.7.10 classic, lit again for Minecraft 1.21.1.**

You will need three parts copper, one part tin and a crucible. Bronze mixes at 1,357 K. A crucible of stone melts at 1,375 K. That leaves you 18 degrees to get it right, and nobody is going to stop you from getting it wrong.

![Two crucibles on brick burning boxes, one of them pouring molten metal into a mold](docs/images/crucible.png)

This is an unofficial port of [GregTech 6](https://github.com/GregTech6/gregtech6), the tech mod that thinks a furnace is cheating. It takes the game from Minecraft 1.7.10 to **NeoForge 1.21.1** and keeps it as it was: the same materials, recipes, machines, numbers and names. Only the code underneath is new.

> **This is an early alpha.** Nearly everything is in and tested by machine, but nobody has played it from the first ore to the last reactor. Expect bugs, and keep backups.

## It starts with a hammer

There is no magic block that turns ore into progress. You hammer ore into dust, melt it over a fire you lit yourself, pour it into a mold and beat the result into shape on an anvil. Your first plate will feel earned.

Then steam arrives. Boilers push engines, turbines turn axles, axles turn gearboxes, and each of them has a limit you will discover by exceeding it.

## It ends with a star in a ring

![A turning axle drives a dynamo, which charges a battery box, which powers an oven](docs/images/electricity.png)

Rotation becomes current, and current brings circuits, lasers, robot arms and machines the size of houses. Wires lose voltage along the way and burn up if you ask too much of them. Leave a running electric machine out in the rain and it will explode. That is not a bug. We checked.

![A ring-shaped fusion reactor](docs/images/fusion.png)

At the far end wait nuclear reactors that can melt down, matter you build out of energy, and fusion.

## What's in it

| | |
|---|---|
| **1,796 materials** | with their own melting points, weights and tempers |
| **About 700,000 machine recipes** | nearly all worked out from rules when needed, so they don't fill your memory |
| **73 large machines** | from the coke oven to the fusion reactor |
| **A world made of rock layers** | follow the stones on the ground, or knock on the rock with a hammer and listen |
| **Dungeons** | with treasure, libraries and someone else's abandoned workshop |
| **80 kinds of bumblebee** | who take genetics more seriously than you do |
| **Sandwiches** | that you stack yourself, however unwise |

![A room in a dungeon, with a green carpet, plants and an enchanting table](docs/images/dungeon.png)

## Is it really the same?

That question has its own test suite. We ran the original mod, wrote down what it does, and compare the port with that: recipes in both directions, tooltips line by line, reactors tick by tick, and whole dungeons block by block. More than 2,000 tests do this, many of them on a real Minecraft server.

[The parity list](docs/PARITY.md) says what matches, what is missing and where we chose to differ.

## Playing it

1. Install [NeoForge](https://neoforged.net) 21.1.268 or newer for Minecraft 1.21.1.
2. Download the jar from the [releases](https://github.com/TarminaRX/gregtech-6-rekindled/releases) and put it into the `mods` folder.
3. Start a **new world**. Worlds from 1.7.10 cannot be converted.

Two other mods are worth adding. Neither is required:

- **[JEI](https://modrinth.com/mod/jei)** shows every recipe. It also needs [Mezz Config](https://modrinth.com/mod/mezzconfig). EMI is not recommended yet.
- **[Polymorph](https://modrinth.com/mod/polymorph)** lets you choose when two recipes take the same ingredients.

### Five things to know before your first night

1. **Pick up the rocks lying around.** They make your first tools and tell you what is below.
2. **Logs don't smelt into charcoal** in a furnace.
3. **Machines hate rain, water and fire.** Give them a roof.
4. **Ore lies in layers**, not in vanilla's veins. If you prefer big veins, there is a setting for that.
5. **If something seems needlessly harsh, look in the settings.** The original let you turn a lot of it off, and so do we.

## Building it yourself

You need **Java 21**. Gradle comes with the project.

```sh
./gradlew assemble    # puts the mod into build/libs
./gradlew runClient   # starts the game with it
./gradlew test        # runs all tests, which takes a while
```

## Looking inside

- [Architecture](docs/ARCHITECTURE.md): how the code is organised, and why
- [Parity](docs/PARITY.md): progress against the original
- [Analysis](docs/ANALYSIS.md): a study of the original mod

The mod's id is still `gregtech`, so items are called `gregtech:plate/bronze` and the like.

## Credit where it's due

GregTech is the work of **Gregorius Techneticies**, who spent years on ideas that other mods are still catching up with. This project only carries them to a newer game. It is not affiliated with or endorsed by the author, so please keep our bugs away from the original project.

The code is LGPL-3.0-or-later, like the original ([COPYING.LESSER](COPYING.LESSER), [COPYING](COPYING)). The original textures are CC0. The GregTech logo is not used.
