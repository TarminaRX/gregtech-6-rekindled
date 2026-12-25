package gregtech.machine.multiblock.special;

import gregtech.TestLevels;
import gregtech.machine.TestSite;
import gregtech.machine.multiblock.MultiblockSite;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.function.Consumer;

/** Clears more room than a {@link MultiblockSite}, or room elsewhere, and loads the chunks there. */
final class SpecialSite {
    private SpecialSite() {}

    /** @param from one corner, seen from the centre of the site. {@code to} is the other one */
    static void on(MinecraftServer server, BlockPos from, BlockPos to, Consumer<MultiblockSite> test) {
        TestSite.on(server, small -> {
            MultiblockSite site = new MultiblockSite(small, new ArrayList<>());
            BlockPos one = site.center().offset(from);
            BlockPos other = site.center().offset(to);
            for (int x = one.getX() >> 4; x <= other.getX() >> 4; x++) {
                for (int z = one.getZ() >> 4; z <= other.getZ() >> 4; z++) TestLevels.loadEntities(site.level(), new BlockPos(x << 4, 0, z << 4));
            }
            clear(site.level(), one, other);
            try {
                test.accept(site);
            } finally {
                clear(site.level(), one, other);
            }
        });
    }

    private static void clear(ServerLevel level, BlockPos one, BlockPos other) {
        BlockPos.betweenClosed(one, other).forEach(pos -> {
            if (!level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
    }
}
