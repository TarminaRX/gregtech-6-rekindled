package gregtech.paint;

import gregtech.block.building.ColoredBlock;
import gregtech.block.building.ColoredSlabBlock;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Blocks that become another block when they are painted, because each of their colours is one: building blocks, grass,
 * and what vanilla has in all colours. Colours do not mix there.
 *
 * <p>Concrete came to vanilla after the original. It is painted like the original's own.
 */
final class ColoredBlocks {
    /** What vanilla has in sixteen colours, and what it is without one if a can can take the colour away. */
    private static final Map<String, @Nullable Block> FAMILIES = families();
    private static final Map<Block, Block> WITHOUT_COLOR = new HashMap<>();
    private static final Map<Block, Map<DyeColor, Block>> VANILLA = new HashMap<>();

    static {
        FAMILIES.forEach((name, plain) -> {
            Map<DyeColor, Block> colors = new HashMap<>();
            for (DyeColor color : DyeColor.values()) {
                Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(color.getName() + "_" + name)).orElseThrow();
                colors.put(color, block);
                VANILLA.put(block, colors);
                if (plain != null) WITHOUT_COLOR.put(block, plain);
            }
            if (plain != null) VANILLA.put(plain, colors);
        });
    }

    private ColoredBlocks() {}

    private static Map<String, @Nullable Block> families() {
        Map<String, @Nullable Block> families = new HashMap<>();
        for (String name : List.of("wool", "carpet", "concrete", "concrete_powder")) families.put(name, null);
        families.put("terracotta", Blocks.TERRACOTTA);
        families.put("stained_glass", Blocks.GLASS);
        families.put("stained_glass_pane", Blocks.GLASS_PANE);
        return families;
    }

    private static boolean isDyedGrass(BlockState state) {
        return GTGround.GRASSES.values().stream().anyMatch(grass -> state.is(grass.block().get()));
    }

    /** @return whether it is another block now */
    static boolean paint(Level level, BlockPos pos, DyeColor color) {
        BlockState state = level.getBlockState(pos);
        return replace(level, pos, state, painted(state, color));
    }

    private static @Nullable Block painted(BlockState state, DyeColor color) {
        if (state.is(Blocks.GRASS_BLOCK) || isDyedGrass(state)) {
            var grass = GTGround.GRASSES.get(color);
            return grass == null ? null : grass.block().get();
        }
        if (state.getBlock() instanceof ColoredSlabBlock slab) return GTBuildingBlocks.slab(slab.kind(), color).get();
        if (state.getBlock() instanceof ColoredBlock block) return GTBuildingBlocks.block(block.kind(), color).get();
        Map<DyeColor, Block> colors = VANILLA.get(state.getBlock());
        return colors == null ? null : colors.get(color);
    }

    /** Wool, carpets and building blocks stay as they are. */
    static boolean strip(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return replace(level, pos, state, isDyedGrass(state) ? Blocks.GRASS_BLOCK : WITHOUT_COLOR.get(state.getBlock()));
    }

    private static boolean replace(Level level, BlockPos pos, BlockState before, @Nullable Block after) {
        return after != null && !before.is(after) && level.setBlock(pos, after.withPropertiesOf(before), Block.UPDATE_ALL);
    }
}
