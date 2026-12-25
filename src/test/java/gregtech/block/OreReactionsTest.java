package gregtech.block;

import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ores burn, go off and react with water like the material in them, as the original's PrefixBlock. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class OreReactionsTest {
    private static final BlockPos ORE = new BlockPos(8, 120, 8);

    private static Block ore(String ground, OreKind kind, String material) {
        return GTOreBlocks.all().get(OreBlockTypes.get(ground, kind)).get(MaterialCatalog.get().material(material)).get();
    }

    @Test
    void flammableOresBurnAndOthersDoNot(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Block coal = ore("stone", OreKind.NORMAL, "Coal");
        assertEquals(100, coal.defaultBlockState().getFlammability(level, ORE, Direction.UP));
        assertEquals(100, ore("gravel", OreKind.NORMAL, "Coal").defaultBlockState().getFireSpreadSpeed(level, ORE, Direction.UP));
        assertEquals(0, ore("stone", OreKind.NORMAL, "Copper").defaultBlockState().getFlammability(level, ORE, Direction.UP));
        assertEquals(0, ore("bedrock", OreKind.NORMAL, "Coal").defaultBlockState().getFlammability(level, ORE, Direction.UP));
    }

    @Test
    void sodiumOreTakesTheWaterNextToItAndBlowsUp(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        TestLevels.loadEntities(level, ORE);
        level.setBlockAndUpdate(ORE, ore("stone", OreKind.NORMAL, "Sodium").defaultBlockState());
        level.setBlockAndUpdate(ORE.east(), Blocks.WATER.defaultBlockState());
        assertTrue(MaterialReactions.reactAsOre(level, ORE, MaterialCatalog.get().material("Sodium")));
        assertFalse(level.getBlockState(ORE.east()).is(Blocks.WATER));
        assertTrue(level.getBlockState(ORE).isAir());
        level.setBlockAndUpdate(ORE, ore("stone", OreKind.NORMAL, "Copper").defaultBlockState());
        level.setBlockAndUpdate(ORE.east(), Blocks.WATER.defaultBlockState());
        assertFalse(MaterialReactions.reactAsOre(level, ORE, MaterialCatalog.get().material("Copper")));
        assertTrue(level.getBlockState(ORE.east()).is(Blocks.WATER));
        level.setBlockAndUpdate(ORE, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(ORE.east(), Blocks.AIR.defaultBlockState());
    }

    @Test
    void phosphorusOreGoesOffNextToLava(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        level.setBlockAndUpdate(ORE, ore("stone", OreKind.NORMAL, "Phosphorus").defaultBlockState());
        assertFalse(MaterialReactions.reactAsOre(level, ORE, MaterialCatalog.get().material("Phosphorus")));
        level.setBlockAndUpdate(ORE.above(), Blocks.LAVA.defaultBlockState());
        assertTrue(MaterialReactions.reactAsOre(level, ORE, MaterialCatalog.get().material("Phosphorus")));
        assertTrue(level.getBlockState(ORE).isAir());
        level.setBlockAndUpdate(ORE.above(), Blocks.AIR.defaultBlockState());
    }
}
