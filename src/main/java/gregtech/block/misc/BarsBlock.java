package gregtech.block.misc;

import gregtech.material.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;

/**
 * Bars on up to four edges of a block. They do not connect to anything by themselves: every side is put there by hand, and
 * takes one more item, see {@link BarsItem}.
 */
public final class BarsBlock extends Block implements OfMaterial {
    public static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    private static final int WOOD_FLAMMABILITY = 150;
    private static final Map<Direction, VoxelShape> OUTLINES = sides(1);
    private static final Map<Direction, VoxelShape> WALLS = sides(2);

    private final BarsType type;

    public BarsBlock(BarsType type) {
        super(properties(type));
        this.type = type;
        BlockState state = defaultBlockState();
        for (Direction side : SIDES) state = state.setValue(propertyOf(side), false);
        registerDefaultState(state);
    }

    private static BlockBehaviour.Properties properties(BarsType type) {
        boolean isWood = type == BarsType.WOOD;
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().strength(5, type.blastResistance()).noOcclusion()
                .mapColor(isWood ? MapColor.WOOD : MapColor.METAL).sound(isWood ? SoundType.WOOD : SoundType.METAL)
                .isValidSpawn((state, level, pos, entity) -> false).isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false);
        return isWood ? properties.ignitedByLava() : properties.requiresCorrectToolForDrops();
    }

    private static Map<Direction, VoxelShape> sides(int thickness) {
        return Map.of(Direction.NORTH, box(0, 0, 0, 16, 16, thickness), Direction.SOUTH, box(0, 0, 16 - thickness, 16, 16, 16),
                Direction.WEST, box(0, 0, 0, thickness, 16, 16), Direction.EAST, box(16 - thickness, 0, 0, 16, 16, 16));
    }

    public static BooleanProperty propertyOf(Direction side) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
    }

    static List<Direction> sidesOf(BlockState state) {
        return SIDES.stream().filter(side -> state.getValue(propertyOf(side))).toList();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.forEach(side -> builder.add(propertyOf(side)));
    }

    @Override
    public Material material() {
        return type.material();
    }

    /** Whoever holds more of them can aim at the whole block. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        List<Direction> sides = sidesOf(state);
        return sides.size() != 1 || context.isHoldingItem(asItem()) ? Shapes.block() : OUTLINES.get(sides.getFirst());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (Spikes.letsThrough(context)) return Shapes.empty();
        VoxelShape shape = Shapes.empty();
        for (Direction side : sidesOf(state)) shape = Shapes.or(shape, WALLS.get(side));
        return shape;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType computation) {
        return false;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return !type.isBossProof() || !(entity instanceof WitherBoss || entity instanceof EnderDragon);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return type == BarsType.WOOD ? WOOD_FLAMMABILITY : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getFlammability(state, level, pos, side);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = defaultBlockState();
        for (Direction side : sidesOf(state)) rotated = rotated.setValue(propertyOf(rotation.rotate(side)), true);
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = defaultBlockState();
        for (Direction side : sidesOf(state)) mirrored = mirrored.setValue(propertyOf(mirror.mirror(side)), true);
        return mirrored;
    }
}
