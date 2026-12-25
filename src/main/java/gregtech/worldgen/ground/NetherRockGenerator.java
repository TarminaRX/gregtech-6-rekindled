package gregtech.worldgen.ground;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.NewChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Rocks, gems and flint that lie around in the nether, some of them only on certain ground. */
final class NetherRockGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.nether.WorldgenRacks";
    private static final int TRIES = 16;
    private static final int LOWEST_START = 47;
    private static final int STARTS = 80;
    private static final int LONGEST_FALL = 40;
    private static final int CHOICES = 24;

    /** Puts something on the ground. */
    interface Placer {
        void place(WorldGenLevel level, BlockPos pos, ItemStack rock);
    }

    private final String name;
    private final Placer placer;

    NetherRockGenerator(String name, Placer placer) {
        this.name = name;
        this.placer = placer;
    }

    @Override
    public void generate(NewChunk chunk) {
        Random random = chunk.random(name);
        if (random.nextBoolean()) return;
        for (int i = 0; i < TRIES; i++) {
            int x = chunk.minX() + random.nextInt(16);
            int z = chunk.minZ() + random.nextInt(16);
            int start = random.nextInt(STARTS) + LOWEST_START;
            for (int y = start; y > start - LONGEST_FALL; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState ground = chunk.level().getBlockState(pos);
                if (ground.getBlock() instanceof LiquidBlock || ground.getBlock() instanceof FarmBlock) break;
                if (!isGround(ground)) continue;
                if (isReplaceable(chunk.level().getBlockState(pos.above()))) placer.place(chunk.level(), pos.above(), choose(ground, random));
                break;
            }
        }
    }

    private static boolean isGround(BlockState state) {
        return Surroundings.isRock(state) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(BlockTags.SOUL_SPEED_BLOCKS);
    }

    private static boolean isReplaceable(BlockState state) {
        return state.isAir() || state.getBlock() instanceof BushBlock || state.getBlock() instanceof SnowLayerBlock
                || state.getBlock() instanceof BaseFireBlock || state.is(BlockTags.LEAVES);
    }

    static ItemStack choose(BlockState ground, Random random) {
        boolean isBrick = ground.is(Blocks.NETHER_BRICKS);
        boolean isSoul = ground.is(BlockTags.SOUL_SPEED_BLOCKS);
        int choice = random.nextInt(CHOICES);
        return switch (choice) {
            case 0 -> stack("gem", "NetherQuartz");
            case 1 -> stack("gem", "Glowstone");
            case 2 -> debris(random);
            case 3 -> isBrick ? debris(random) : stack("gem", "NetherQuartz");
            case 4 -> isBrick ? debris(random) : stack("gem", "Glowstone");
            case 5 -> isBrick ? debris(random) : stack("rockGt", "Obsidian");
            case 6, 7 -> isSoul ? stack("gem", "Gloomstone") : flint();
            case 8, 9, 10, 11 -> isSoul ? stack("gem", "NetherQuartz") : flint();
            case 12 -> stack("rockGt", "Obsidian");
            case 13, 14, 15 -> stack("rockGt", "Basalt");
            default -> ground.is(Blocks.GRAVEL) ? flint() : stack("rockGt", "Blackstone");
        };
    }

    private static ItemStack debris(Random random) {
        return stack(random.nextInt(4) == 0 ? "oreRaw" : "rockGt", "AncientDebris");
    }

    private static ItemStack flint() {
        return new ItemStack(Items.FLINT);
    }

    private static ItemStack stack(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }
}
