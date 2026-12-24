package gregtech.worldgen;

import gregtech.registry.GTRocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Finds the blocks that the exported data means. */
final class OriginalBlocks {
    private OriginalBlocks() {}

    static BlockState stateOf(String id, int meta) {
        // Damage value 0 was the one that looks like stone.
        if (id.equals("minecraft:monster_egg") && meta == 0) return Blocks.INFESTED_STONE.defaultBlockState();
        return GTRocks.findOriginal(id, meta)
                .map(block -> block.get().defaultBlockState())
                .orElseGet(() -> vanillaState(id, meta));
    }

    private static BlockState vanillaState(String id, int meta) {
        ResourceLocation location = ResourceLocation.parse(id);
        if (meta != 0 || !BuiltInRegistries.BLOCK.containsKey(location)) {
            throw new IllegalStateException("World generation needs the unknown block " + id + " with damage value " + meta);
        }
        return BuiltInRegistries.BLOCK.get(location).defaultBlockState();
    }
}
