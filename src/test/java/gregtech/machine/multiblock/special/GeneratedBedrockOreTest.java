package gregtech.machine.multiblock.special;

import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.material.Material;
import gregtech.recipe.BedrockOres;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.OreDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A bedrock drill at the end of a player's way: on an ore that the game itself has generated. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(60)
class GeneratedBedrockOreTest {
    private static final int DRILL = 17999;
    private static final int PIECES = 2_000;

    @Test
    void theDrillDigsWhatWasGenerated(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "drill");
        try {
            ChunkPos chunk = chunkWithOre(level.getSeed());
            level.getChunk(chunk.x, chunk.z);
            BlockPos main = chunk.getBlockAt(8, level.getMinBuildHeight() + 5, 8);
            // The player has dug a shaft down to the bedrock.
            BlockPos.betweenClosed(main.offset(-1, -4, -1), main.offset(1, 2, 1)).forEach(pos -> level.removeBlock(pos, false));
            var block = GTMultiblocks.mains().get(DRILL).get();
            level.setBlockAndUpdate(main, block.defaultBlockState().setValue(block.facingProperty(), Direction.UP));
            MultiblockSite.forEachPart(DRILL, main, Direction.UP,
                    (pos, part) -> level.setBlockAndUpdate(pos, GTMultiblocks.part(MultiblockSite.anyOf(part)).defaultBlockState()));
            var drill = (BedrockDrillBlockEntity) level.getBlockEntity(main);
            drill.formation().check();
            assertTrue(drill.formation().isFormed());
            assertTrue(drill.ores().size() >= 2, drill.ores().toString());

            Material ore = drill.ores().getFirst();
            assertEquals(Set.of(ore), Set.copyOf(drill.ores()));
            Set<Material> expected = BedrockOres.yields(ore).stream().map(yield -> yield.material()).collect(Collectors.toSet());
            int found = 0;
            for (int i = 0; i < PIECES; i++) {
                level.getCapability(Capabilities.FluidHandler.BLOCK, main, Direction.UP).fill(MultiblockSite.fluid("lubricant", 100), FluidAction.EXECUTE);
                level.getCapability(GTCapabilities.ENERGY_RECEIVER, main, Direction.UP).insert(EnergyType.ROTATION, 2_048, 16, false);
                drill.work(1);
                ItemStack piece = level.getCapability(Capabilities.ItemHandler.BLOCK, main, Direction.WEST).extractItem(0, 64, false);
                assertEquals(1, piece.getCount());
                var content = MaterialItemLookup.contentOf(piece);
                if (content.isPresent() && content.get().form().name().startsWith("ore")) {
                    assertTrue(expected.contains(content.get().material()), piece.toString());
                    found++;
                }
            }
            double mean = PIECES * drill.ores().size() / 128.0;
            assertTrue(Math.abs(found - mean) < 5 * Math.sqrt(mean), found + " pieces of ore instead of " + mean);
        } finally {
            TerrainLevel.close(level);
        }
    }

    private static ChunkPos chunkWithOre(long seed) {
        for (int i = 0; i < 100_000; i++) {
            ChunkPos chunk = new ChunkPos(i % 300, i / 300);
            if (OreDimension.OVERWORLD.hasOreInBedrock(seed, chunk)) return chunk;
        }
        throw new AssertionError("No ore far and wide");
    }
}
