package gregtech.registry;

import gregtech.GregTech;
import gregtech.worldgen.dungeon.DungeonPiece;
import gregtech.worldgen.dungeon.DungeonPlacement;
import gregtech.worldgen.dungeon.DungeonStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The original's large dungeons. Where they are is in {@code data/gregtech/worldgen}. */
public final class GTDungeons {
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, GregTech.MOD_ID);
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, GregTech.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<DungeonStructure>> DUNGEON =
            STRUCTURES.register("dungeon", () -> () -> DungeonStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("dungeon_chunk", () -> (StructurePieceType.ContextlessType) DungeonPiece::new);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<DungeonPlacement>> GRID =
            PLACEMENTS.register("dungeon_grid", () -> () -> DungeonPlacement.CODEC);

    private GTDungeons() {}

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        PLACEMENTS.register(modBus);
    }
}
