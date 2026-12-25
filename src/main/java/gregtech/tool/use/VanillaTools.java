package gregtech.tool.use;

import gregtech.tool.Hammerable;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * What tools do to blocks of vanilla, as the original's {@code ToolCompat} does it. Blocks of this mod answer for
 * themselves.
 *
 * <p>Where 1.7.10 kept a direction in the damage value, this changes the matching property. Newer blocks with a front
 * are treated like the old ones they resemble.
 */
public final class VanillaTools {
    /** Turning a log or pillar. */
    static final long TURNING_PILLAR = 5_000;
    static final long CYCLING_PISTON = 2_000;
    static final long CYCLING_FRONT = 2_500;
    static final long CHANGING_RAIL = 2_000;
    static final long NORMAL = Hammerable.NORMAL_EFFORT;

    /** In the order of the old damage values, which is also the order in which a soft hammer cycles. */
    private static final List<Direction> ALL_SIDES = List.of(Direction.values());
    private static final List<Direction> HORIZONTAL = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    private static final List<Direction> HOPPER_SIDES = List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);

    private VanillaTools() {}

    /**
     * @param effort compared to {@link Hammerable#NORMAL_EFFORT}
     * @param change what happens in the world; only called on the server
     */
    public record Reaction(long effort, Runnable change) {}

    /** What the tool would do, without doing it yet. Empty if it does nothing here. */
    public static Optional<Reaction> find(OldTool tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        return Optional.ofNullable(switch (tool) {
            case WRENCH, MONKEY_WRENCH -> wrench(level, pos, state, context);
            case SOFT_HAMMER -> softHammer(level, pos, state);
            case SCREWDRIVER -> screwdriver(level, pos, state);
            case CROWBAR -> crowbar(level, pos, state);
            case AXE, SAW, KNIFE -> VanillaLogs.peel(tool, context, state);
        });
    }

    private static @Nullable Reaction wrench(Level level, BlockPos pos, BlockState state, UseOnContext context) {
        Block block = state.getBlock();
        Reaction pillar = turnPillar(level, pos, state);
        if (pillar != null) return pillar;
        if (block == Blocks.CRAFTING_TABLE || block == Blocks.BOOKSHELF) return takeApart(level, pos, state);

        Direction target = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
        DirectionProperty facing = facingOf(state);
        boolean hasOldFront = isPistonLike(block) || hasHorizontalFront(block) || block instanceof HopperBlock;
        if (hasOldFront && facing != null && state.getValue(facing) == target) {
            if (block instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED)) return null;
            return takeApart(level, pos, state);
        }
        if (isPistonLike(block)) {
            return isExtended(state) ? null : face(level, pos, state, facing, target, NORMAL);
        }
        if (hasHorizontalFront(block) && target.getAxis().isHorizontal()) return face(level, pos, state, facing, target, NORMAL);
        if (block instanceof HopperBlock && target != Direction.UP) return face(level, pos, state, facing, target, NORMAL);

        if (block instanceof BaseRailBlock || block instanceof DiodeBlock || block instanceof PistonHeadBlock
                || block instanceof MovingPistonBlock || block instanceof PistonBaseBlock) {
            return null;
        }
        return rotate(level, pos, state, facing, target);
    }

    private static @Nullable Reaction softHammer(Level level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof RedstoneLampBlock) {
            return quietly(level, pos, state.cycle(RedstoneLampBlock.LIT), NORMAL);
        }
        if (block == Blocks.POWERED_RAIL || block == Blocks.ACTIVATOR_RAIL) {
            return quietly(level, pos, state.cycle(BlockStateProperties.POWERED), NORMAL);
        }
        Reaction pillar = turnPillar(level, pos, state);
        if (pillar != null) return pillar;
        DirectionProperty facing = facingOf(state);
        if (facing == null) return null;
        if (isPistonLike(block)) return isExtended(state) ? null : cycle(level, pos, state, facing, ALL_SIDES, CYCLING_PISTON);
        if (hasHorizontalFront(block)) return cycle(level, pos, state, facing, HORIZONTAL, CYCLING_FRONT);
        // The original sends every hopper to the north but one that faces down, which it turns upwards. Hoppers cannot
        // face upwards any longer, so they go round instead.
        if (block instanceof HopperBlock) return cycle(level, pos, state, facing, HOPPER_SIDES, CYCLING_FRONT);
        return null;
    }

    /** Turns repeaters and comparators clockwise, and keeps their delay and mode. */
    private static @Nullable Reaction screwdriver(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof DiodeBlock)) return null;
        Direction facing = state.getValue(DiodeBlock.FACING);
        return change(level, pos, state.setValue(DiodeBlock.FACING, facing.getClockWise()), NORMAL);
    }

    /** Changes the shape of a rail. Only the ordinary one has curves. Its neighbours are not told, so nothing undoes it. */
    private static @Nullable Reaction crowbar(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BaseRailBlock rail)) return null;
        Property<RailShape> property = rail.getShapeProperty();
        int shapes = rail instanceof RailBlock ? RailShape.values().length : RailShape.ASCENDING_SOUTH.ordinal() + 1;
        RailShape next = RailShape.values()[(state.getValue(property).ordinal() + 1) % shapes];
        if (!property.getPossibleValues().contains(next)) return null;
        return quietly(level, pos, state.setValue(property, next), CHANGING_RAIL);
    }

    // Shared steps

    /** Logs and pillars point up, then east, then north. */
    private static @Nullable Reaction turnPillar(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof RotatedPillarBlock) || !state.hasProperty(BlockStateProperties.AXIS)) return null;
        Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
        Direction.Axis next = switch (axis) {
            case Y -> Direction.Axis.X;
            case X -> Direction.Axis.Z;
            case Z -> Direction.Axis.Y;
        };
        return change(level, pos, state.setValue(BlockStateProperties.AXIS, next), TURNING_PILLAR);
    }

    /** Takes the block away as an item. What was inside falls out. */
    private static Reaction takeApart(Level level, BlockPos pos, BlockState state) {
        return new Reaction(NORMAL, () -> {
            ItemStack item = new ItemStack(state.getBlock().asItem());
            if (level.removeBlock(pos, false)) Block.popResource(level, pos, item);
        });
    }

    /** Pistons, dispensers and droppers, which can face every side. */
    private static boolean isPistonLike(Block block) {
        return block instanceof PistonBaseBlock || block instanceof DispenserBlock;
    }

    private static boolean isExtended(BlockState state) {
        return state.getBlock() instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED);
    }

    /** Pumpkins, furnaces and chests. */
    private static boolean hasHorizontalFront(Block block) {
        return block instanceof CarvedPumpkinBlock || block instanceof AbstractFurnaceBlock || block instanceof ChestBlock
                || block instanceof EnderChestBlock;
    }

    private static @Nullable Reaction face(Level level, BlockPos pos, BlockState state, @Nullable DirectionProperty facing,
                                           Direction target, long effort) {
        if (facing == null || !facing.getPossibleValues().contains(target)) return null;
        return new Reaction(effort, () -> level.setBlock(pos, single(level, pos, state).setValue(facing, target), Block.UPDATE_ALL));
    }

    private static @Nullable Reaction cycle(Level level, BlockPos pos, BlockState state, DirectionProperty facing,
                                            List<Direction> order, long effort) {
        int index = order.indexOf(state.getValue(facing));
        Direction next = order.get((index + 1) % order.size());
        return face(level, pos, state, facing, next, effort);
    }

    /**
     * Whatever else has a front. As in Forge for 1.7.10, those that face sideways turn around the vertical axis when
     * aimed at the top or bottom, and those that can face anywhere face where they are aimed.
     */
    private static @Nullable Reaction rotate(Level level, BlockPos pos, BlockState state, @Nullable DirectionProperty facing, Direction target) {
        Block block = state.getBlock();
        if (block instanceof BedBlock || block instanceof DoorBlock || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return null;
        if (state.hasProperty(BlockStateProperties.CHEST_TYPE) && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE) return null;
        BlockState turned;
        if (facing != null && facing.getPossibleValues().size() == ALL_SIDES.size()) {
            if (state.getValue(facing) == target) return null;
            turned = state.setValue(facing, target);
        } else if (target.getAxis().isVertical()) {
            turned = state.rotate(level, pos, target == Direction.UP ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90);
        } else {
            return null;
        }
        if (turned == state || !turned.canSurvive(level, pos)) return null;
        return change(level, pos, turned, NORMAL);
    }

    /** A chest that is turned on its own leaves its partner. */
    private static BlockState single(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return state;
        BlockPos partner = pos.relative(ChestBlock.getConnectedDirection(state));
        BlockState other = level.getBlockState(partner);
        if (other.getBlock() instanceof ChestBlock) level.setBlock(partner, other.setValue(ChestBlock.TYPE, ChestType.SINGLE), Block.UPDATE_ALL);
        return state.setValue(ChestBlock.TYPE, ChestType.SINGLE);
    }

    private static Reaction change(Level level, BlockPos pos, BlockState changed, long effort) {
        return new Reaction(effort, () -> level.setBlock(pos, changed, Block.UPDATE_ALL));
    }

    /** The original changes these as if it were the client, so that the block does not change itself back at once. */
    private static Reaction quietly(Level level, BlockPos pos, BlockState changed, long effort) {
        return new Reaction(effort, () -> level.setBlock(pos, changed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    /** The property of a front, if the block has one. */
    static @Nullable DirectionProperty facingOf(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof DirectionProperty direction && property.getName().equals("facing")) return direction;
        }
        return null;
    }
}
