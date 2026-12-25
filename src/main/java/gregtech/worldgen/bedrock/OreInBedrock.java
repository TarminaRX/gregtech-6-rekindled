package gregtech.worldgen.bedrock;

import gregtech.registry.GTOreBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** All ores in bedrock, normal and small. */
final class OreInBedrock {
    private static final Set<Block> BLOCKS = Collections.newSetFromMap(new IdentityHashMap<>());

    static {
        GTOreBlocks.all().forEach((type, blocks) -> {
            if (type.host().equals("bedrock")) blocks.values().forEach(block -> BLOCKS.add(block.get()));
        });
    }

    private OreInBedrock() {}

    static boolean is(BlockState state) {
        return BLOCKS.contains(state.getBlock());
    }
}
