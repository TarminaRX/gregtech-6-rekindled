package gregtech.worldgen.dungeon;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A dungeon's chunk in a world that is being generated. Only what falls into the chunk being generated is built, so that every
 * chunk can be built by itself.
 */
final class LevelCanvas implements DungeonCanvas {
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private static final int UPDATE = Block.UPDATE_CLIENTS;

    private final WorldGenLevel level;
    private final BoundingBox box;
    private final Dungeon dungeon;
    /** Wires get their shape once everything around them is there. */
    private final List<BlockPos> wires = new ArrayList<>();

    LevelCanvas(WorldGenLevel level, BoundingBox box, Dungeon dungeon) {
        this.level = level;
        this.box = box;
        this.dungeon = dungeon;
    }

    WorldGenLevel level() {
        return level;
    }

    @Override
    public void set(int x, int y, int z, OldPlacement placement) {
        if (!box.isInside(x, y, z)) return;
        BlockPos pos = new BlockPos(x, y, z);
        switch (placement) {
            case OldPlacement.Block block -> place(pos, block.name(), block.meta());
            case OldPlacement.Machine machine -> OldMachines.place(level, pos, machine, dungeon, lootSeed(pos));
            case OldPlacement.MaterialBlock block -> placeMaterial(pos, block);
            case OldPlacement.Pot pot -> placePot(pos, pot.plant());
        }
    }

    private void place(BlockPos pos, String name, int meta) {
        BlockState state = OldBlockStates.of(name, meta);
        if (state == null) return;
        BlockState below = level.getBlockState(pos.below());
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            // The upper half of an old door only knows its hinge. The lower half knows the rest.
            if (!(below.getBlock() instanceof DoorBlock)) return;
            BlockState lower = below.setValue(DoorBlock.HINGE, state.getValue(DoorBlock.HINGE));
            level.setBlock(pos.below(), lower, UPDATE);
            state = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        } else if (state.getBlock() instanceof DoublePlantBlock && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            if (!(below.getBlock() instanceof DoublePlantBlock)) return;
            state = below.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
        }
        if (state.getBlock() instanceof RedstoneTorchBlock) {
            // Lit once the world runs, which tells wires and pistons around: then piston doors stand as they should.
            level.setBlock(pos, state.setValue(RedstoneTorchBlock.LIT, false), UPDATE);
            level.scheduleTick(pos, state.getBlock(), 2);
            return;
        }
        level.setBlock(pos, state, UPDATE);
        if (state.getBlock() instanceof RedStoneWireBlock) wires.add(pos);
        if (name.equals("minecraft:flowing_water")) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
    }

    private void placeMaterial(BlockPos pos, OldPlacement.MaterialBlock block) {
        String form = formOf(block.name());
        var found = MaterialItemLookup.find(MaterialCatalog.get().form(form), MaterialCatalog.get().material(block.material()));
        if (found.isPresent() && found.get() instanceof BlockItem item) {
            level.setBlock(pos, item.getBlock().defaultBlockState(), UPDATE);
        } else if (MISSING.add(form + " " + block.material())) {
            GregTech.LOGGER.warn("Dungeons need {} of {}, which does not exist yet", form, block.material());
        }
    }

    /** "gregtech:gt.meta.crate.64.dust" holds crateGt64Dust, "gregtech:gt.meta.storage.raw" is blockRaw. */
    static String formOf(String name) {
        String path = name.substring(name.indexOf(':') + 1);
        if (path.equals("gt.meta.storage.raw")) return "blockRaw";
        String kind = path.substring("gt.meta.crate.".length());
        boolean isLarge = kind.startsWith("64.");
        if (isLarge) kind = kind.substring(3);
        return "crateGt" + (isLarge ? "64" : "") + Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
    }

    private void placePot(BlockPos pos, String plant) {
        int separator = plant.lastIndexOf(':');
        BlockState flower = OldBlockStates.of(plant.substring(0, separator), Integer.parseInt(plant.substring(separator + 1)));
        Block potted = flower == null ? Blocks.FLOWER_POT : ((FlowerPotBlock) Blocks.FLOWER_POT).getFullPotsView()
                .getOrDefault(BuiltInRegistries.BLOCK.getKey(flower.getBlock()), () -> Blocks.FLOWER_POT).get();
        level.setBlock(pos, potted.defaultBlockState(), UPDATE);
    }

    /** Gives every wire the shape that its neighbours want. */
    void finish() {
        for (BlockPos pos : wires) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof RedStoneWireBlock) level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), UPDATE);
        }
    }

    private long lootSeed(BlockPos pos) {
        return dungeon.seed() * 31 + pos.asLong();
    }

    @Override
    public boolean isOpaque(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return level.getBlockState(pos).isSolidRender(level, pos);
    }

    @Override
    public boolean isWeak(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof FallingBlock || !state.isSolidRender(level, pos) || state.is(BlockTags.SAND);
    }

    @Override
    public boolean isUnbreakable(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return level.getBlockState(pos).getDestroySpeed(level, pos) < 0;
    }

    @Override
    public boolean isLiquid(int x, int y, int z) {
        return !level.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty();
    }

    @Override
    public boolean canSeeSky(int x, int y, int z) {
        return y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    @Override
    public boolean isOpenOrWood(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || !state.isSolidRender(level, pos);
    }

    @Override
    public int bottom() {
        return level.getMinBuildHeight();
    }

    @Override
    public int top() {
        return level.getMaxBuildHeight();
    }
}
