package gregtech.worldgen.dungeon;

import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** A vault full of barrels, gas cylinders and crates of materials. */
class StorageRoom extends Vault {
    static final String CRATE_DUST = "gregtech:gt.meta.crate.dust", CRATE_INGOT = "gregtech:gt.meta.crate.ingot", CRATE_PLATE = "gregtech:gt.meta.crate.plate",
            CRATE_GEM = "gregtech:gt.meta.crate.gem", CRATE_RAW = "gregtech:gt.meta.crate.raw", CRATE_64_DUST = "gregtech:gt.meta.crate.64.dust",
            CRATE_64_INGOT = "gregtech:gt.meta.crate.64.ingot", CRATE_64_PLATE = "gregtech:gt.meta.crate.64.plate", CRATE_64_GEM = "gregtech:gt.meta.crate.64.gem",
            CRATE_64_RAW = "gregtech:gt.meta.crate.64.raw";
    static final List<String> DUSTS = List.of("Salt", "Salt", "Sylvite", "Sylvite", "Gunpowder", "Gunpowder", "Gunpowder", "Bone", "Bone", "Asphalt", "Asphalt", "Clay", "ClayBrown", "ClayRed", "Bentonite", "Palygorskite", "Kaolinite", "Porcelain", "RareEarth", "Sugar", "Cocoa", "Coffee", "Vanilla", "PepperBlack", "Curry", "Wheat", "Barley", "Rye", "Rice", "Oat", "AbyssalOat", "Corn", "Potato", "WaxBee", "WaxRefractory", "Blaze", "Breeze", "Blizz", "Blitz", "Basalz");
    static final List<String> WOODS = List.of("Oak", "Birch", "Spruce", "Junglewood", "Acacia", "DarkOak", "Crimsonwood", "Warpedwood", "WoodCompressed", "WoodRubber", "Maple", "Willow", "BlueMahoe", "Hazel", "Cinnamonwood", "Coconutwood", "Rainbowood", "BlueSpruce", "Livingwood", "Greatwood", "Silverwood", "WoodTreated", "Weedwood", "Skyroot");
    static final List<String> GEMS = List.of("EnderPearl", "EnderPearl", "EnderEye", "Diamond", "PinkDiamond", "Emerald", "Aquamarine", "Ruby", "GreenSapphire", "BlueSapphire", "Amethyst", "Craponite", "Amber", "VoidQuartz", "NetherQuartz", "NetherQuartz", "MilkyQuartz", "MilkyQuartz", "CertusQuartz", "ChargedCertusQuartz", "Lapis", "Lapis", "Lapis", "Redstone", "Redstone", "Redstone", "Glowstone", "Glowstone", "Gloomstone", "Apatite", "Apatite", "Apatite", "Coal", "Coal", "Coal", "Coal", "Coal", "Charcoal", "Charcoal", "Charcoal", "Charcoal", "Charcoal", "Lignite", "Lignite", "Lignite", "Lignite", "Lignite");
    static final List<String> METALS = List.of("Copper", "Copper", "Tin", "Bronze", "Iron", "Iron", "Iron", "Steel", "Steel", "StainlessSteel", "StainlessSteel", "DamascusSteel");
    static final List<String> ORES = List.of("Rutile", "Rutile", "Pyrolusite", "Pyrolusite", "Pyrolusite", "Hematite", "Hematite", "Hematite", "Hematite", "Hematite", "Cassiterite", "Cassiterite", "Cassiterite", "Cassiterite", "Cassiterite", "Zeolite", "Pollucite", "Borax", "BrownLimonite", "YellowLimonite", "Garnierite", "Scheelite", "Wolframite", "Ferberite", "Huebnerite", "Tungstate", "Realgar", "Cinnabar", "Molybdenite", "Sphalerite", "Stibnite", "Pentlandite", "Chalcopyrite", "Arsenopyrite", "Cobaltite", "Galena", "Cooperite", "Tetrahedrite", "Kesterite", "Stannite", "Barite", "Celestine", "Ilmenite", "Bauxite", "Chromite", "Powellite", "Wulfenite", "VanadiumMagnetite", "Bastnasite", "Coltan", "Malachite", "Bromargyrite", "Smithsonite", "Sperrylite");
    
    @Override
    public boolean generate(DungeonRoom room) {
        if (!super.generate(room)) return false;
        
        // Hexorium is from another mod. The original still picks one.
        room.selectHexorium();
        
        String[][] tFluids = {
          {CREOSOTE, SEED_OIL, LUBRICANT, GLUE, LATEX, WATER, PURPLE_DRINK}
        , {CREOSOTE, SEED_OIL, LUBRICANT, GLUE, LATEX, HOLY_WATER, PURPLE_DRINK}
        , {OIL, OIL, SOULSAND_OIL, LIGHT_OIL, MEDIUM_OIL, HEAVY_OIL, EXTRA_HEAVY_OIL}
        };
        int[] tAmounts = {16000, 32000, 64000};
        int[] tIDs = {32714, 32734, 32102};
        
        if (room.cell(1, 0) == 0) {
            if (room.next1in2()) {
                int tType = room.next(tIDs.length);
                for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) {
                    if (room.next1in2()) for (int k = 0; k < 4; k++) {
                        room.set(12+i, 1+k, 6+j, SIDE_UNKNOWN, tIDs[tType], OldTag.make(NBT_TANK, tank(room.select(tFluids[tType]), tAmounts[tType])));
                        if (room.next2in3()) break;
                    } else if (room.next1in2()) {
                        switch(room.next(3)) {
                        case 0: room.set(12+i, 1, 6+j, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000))); break;
                        case 1: room.set(12+i, 1, 6+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, LIGHT_BLUE, NBT_PAINTED, true, NBT_TANK, tank(OXYGEN, 8000))); break;
                        case 2: room.set(12+i, 1, 6+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, YELLOW, NBT_PAINTED, true, NBT_TANK, tank(HELIUM, 8000))); break;
                        }
                    }
                }
            }
        }
        if (room.cell(-1, 0) == 0) {
            if (room.next1in2()) {
                int tType = room.next(tIDs.length);
                for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) {
                    if (room.next1in2()) for (int k = 0; k < 4; k++) {
                        room.set(1+i, 1+k, 6+j, SIDE_UNKNOWN, tIDs[tType], OldTag.make(NBT_TANK, tank(room.select(tFluids[tType]), tAmounts[tType])));
                        if (room.next2in3()) break;
                    } else if (room.next1in2()) {
                        switch(room.next(3)) {
                        case 0: room.set(1+i, 1, 6+j, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000))); break;
                        case 1: room.set(1+i, 1, 6+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, LIGHT_BLUE, NBT_PAINTED, true, NBT_TANK, tank(OXYGEN, 8000))); break;
                        case 2: room.set(1+i, 1, 6+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, YELLOW, NBT_PAINTED, true, NBT_TANK, tank(HELIUM, 8000))); break;
                        }
                    }
                }
            }
        }
        if (room.cell(0, 1) == 0) {
            if (room.next1in2()) {
                int tType = room.next(tIDs.length);
                for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++) {
                    if (room.next1in2()) for (int k = 0; k < 4; k++) {
                        room.set(6+i, 1+k, 12+j, SIDE_UNKNOWN, tIDs[tType], OldTag.make(NBT_TANK, tank(room.select(tFluids[tType]), tAmounts[tType])));
                        if (room.next2in3()) break;
                    } else if (room.next1in2()) {
                        switch(room.next(3)) {
                        case 0: room.set(6+i, 1, 12+j, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000))); break;
                        case 1: room.set(6+i, 1, 12+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, LIGHT_BLUE, NBT_PAINTED, true, NBT_TANK, tank(OXYGEN, 8000))); break;
                        case 2: room.set(6+i, 1, 12+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, YELLOW, NBT_PAINTED, true, NBT_TANK, tank(HELIUM, 8000))); break;
                        }
                    }
                }
            }
        }
        if (room.cell(0, -1) == 0) {
            if (room.next1in2()) {
                int tType = room.next(tIDs.length);
                for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++) {
                    if (room.next1in2()) for (int k = 0; k < 4; k++) {
                        room.set(6+i, 1+k, 1+j, SIDE_UNKNOWN, tIDs[tType], OldTag.make(NBT_TANK, tank(room.select(tFluids[tType]), tAmounts[tType])));
                        if (room.next2in3()) break;
                    } else if (room.next1in2()) {
                        switch(room.next(3)) {
                        case 0: room.set(6+i, 1, 1+j, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000))); break;
                        case 1: room.set(6+i, 1, 1+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, LIGHT_BLUE, NBT_PAINTED, true, NBT_TANK, tank(OXYGEN, 8000))); break;
                        case 2: room.set(6+i, 1, 1+j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, YELLOW, NBT_PAINTED, true, NBT_TANK, tank(HELIUM, 8000))); break;
                        }
                    }
                }
            }
        }
        
        
        String[] tMetalCrates = {CRATE_DUST, CRATE_DUST, CRATE_INGOT, CRATE_INGOT, CRATE_INGOT, CRATE_INGOT, CRATE_PLATE, CRATE_PLATE, CRATE_64_DUST, CRATE_64_PLATE, CRATE_64_INGOT, CRATE_64_INGOT};
        int[] tStart = {1, 12}, tEnd = {3, 14};
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            switch(room.next(7)) {
            case  0:
                for (int i = tStart[a]; i <= tEnd[a]; i++) for (int j = tStart[b]; j <= tEnd[b]; j++) {
                    if (room.next3in4()) {room.setMaterial(tMetalCrates, i, 1, j, METALS);
                    if (room.next2in3()) {room.setMaterial(tMetalCrates, i, 2, j, METALS);
                    if (room.next1in2()) {room.setMaterial(tMetalCrates, i, 3, j, METALS);
                            if (room.next1in3()) room.ingotsOrPlates(i, 4, j, METALS);
                    } else  if (room.next1in3()) room.ingotsOrPlates(i, 3, j, METALS);
                    } else  if (room.next1in3()) room.ingotsOrPlates(i, 2, j, METALS);
                    } else  if (room.next1in3()) room.ingotsOrPlates(i, 1, j, METALS);
                }
                break;
            case  1:
                for (int i = tStart[a]; i <= tEnd[a]; i++) for (int j = tStart[b]; j <= tEnd[b]; j++) {
                    if (room.next3in4()) {room.setMaterial(room.next1in2() ? CRATE_64_DUST : CRATE_DUST, i, 1, j, DUSTS);
                    if (room.next2in3()) {room.setMaterial(room.next1in3() ? CRATE_64_DUST : CRATE_DUST, i, 2, j, DUSTS);
                    if (room.next1in2()) {room.setMaterial(room.next1in4() ? CRATE_64_DUST : CRATE_DUST, i, 3, j, DUSTS);
                    }}}
                }
                break;
            case  2:
                for (int i = tStart[a]; i <= tEnd[a]; i++) for (int j = tStart[b]; j <= tEnd[b]; j++) {
                    if (room.next3in4()) {room.setMaterial(room.next1in4() ? CRATE_64_GEM : CRATE_GEM, i, 1, j, GEMS);
                    if (room.next2in3()) {room.setMaterial(room.next1in6() ? CRATE_64_GEM : CRATE_GEM, i, 2, j, GEMS);
                    if (room.next1in2()) {room.setMaterial(room.next1in8() ? CRATE_64_GEM : CRATE_GEM, i, 3, j, GEMS);
                    }}}
                }
                break;
            case  3:
                for (int i = tStart[a]; i <= tEnd[a]; i++) for (int j = tStart[b]; j <= tEnd[b]; j++) {
                    if (room.next3in4()) {room.setMaterial(CRATE_64_PLATE, i, 1, j, WOODS);
                    if (room.next2in3()) {room.setMaterial(CRATE_64_PLATE, i, 2, j, WOODS);
                    if (room.next1in2()) {room.setMaterial(CRATE_64_PLATE, i, 3, j, WOODS);
                    }}}
                }
                break;
            case  4:
                for (int i = tStart[a]; i <= tEnd[a]; i++) for (int j = tStart[b]; j <= tEnd[b]; j++) {
                    if (room.next3in4()) {room.setMaterial(room.next1in2() ? CRATE_64_RAW : CRATE_RAW, i, 1, j, ORES);
                    if (room.next2in3()) {room.setMaterial(room.next1in3() ? CRATE_64_RAW : CRATE_RAW, i, 2, j, ORES);
                    if (room.next1in2()) {room.setMaterial(room.next1in4() ? CRATE_64_RAW : CRATE_RAW, i, 3, j, ORES);
                            if (room.next1in4()) room.setMaterial(Originals.BLOCK_RAW, i, 4, j, ORES);
                    } else  if (room.next1in4()) room.setMaterial(Originals.BLOCK_RAW, i, 3, j, ORES);
                    } else  if (room.next1in4()) room.setMaterial(Originals.BLOCK_RAW, i, 2, j, ORES);
                    } else  if (room.next1in4()) room.setMaterial(Originals.BLOCK_RAW, i, 1, j, ORES);
                }
                break;
            case  5:
            case  6:
                // Hexorium and Thaumcraft, which are not there.
                break;
            default:
                // Nothing
                break;
            }
        }
        
        return true;
    }
}
