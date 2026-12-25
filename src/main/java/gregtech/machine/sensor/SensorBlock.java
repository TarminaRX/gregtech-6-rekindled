package gregtech.machine.sensor;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A panel that shows a number about the block behind it, and gives a redstone signal. What it measures is its {@link SensorType}. */
public class SensorBlock extends BaseEntityBlock implements ToolTarget, CoverLimits {
    /** The side with the display. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** The side with what it measures. */
    public static final DirectionProperty MEASURED_SIDE = DirectionProperty.create("measured_side");

    // What the original uses if a block has no numbers of its own.
    private static final float HARDNESS = 1;
    private static final float RESISTANCE = 3;
    private static final double STEEP = 65;
    private static final long SMALL_EFFORT = Hammerable.NORMAL_EFFORT / 10;

    private final SensorType type;
    private final MachineDefinition definition;

    public SensorBlock(SensorType type) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(HARDNESS, RESISTANCE).noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false));
        this.type = type;
        this.definition = type.definition();
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MEASURED_SIDE, Direction.SOUTH));
    }

    public final SensorType type() {
        return type;
    }

    public final MachineDefinition definition() {
        return definition;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Sensors are only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MEASURED_SIDE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SensorBlockEntity(pos, state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        float pitch = context.getPlayer() == null ? 0 : context.getPlayer().getXRot();
        Direction front = pitch >= STEEP ? Direction.UP : pitch <= -STEEP ? Direction.DOWN : context.getHorizontalDirection().getOpposite();
        return facing(defaultBlockState(), front);
    }

    private static BlockState facing(BlockState state, Direction front) {
        return state.setValue(FACING, front).setValue(MEASURED_SIDE, front.getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(MEASURED_SIDE, rotation.rotate(state.getValue(MEASURED_SIDE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(MEASURED_SIDE, mirror.mirror(state.getValue(MEASURED_SIDE)));
    }

    /** Two sixteenths thick, at the side opposite of the display. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case DOWN -> box(0, 14, 0, 16, 16, 16);
            case UP -> box(0, 0, 0, 16, 2, 16);
            case NORTH -> box(0, 0, 14, 16, 16, 16);
            case SOUTH -> box(0, 0, 0, 16, 16, 2);
            case WEST -> box(14, 0, 0, 16, 16, 16);
            case EAST -> box(0, 0, 0, 2, 16, 16);
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // Redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** On all sides but the one that it measures. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction.getOpposite() != state.getValue(MEASURED_SIDE) && level.getBlockEntity(pos) instanceof SensorBlockEntity sensor
                ? sensor.process().signal() : 0;
    }

    // Clicks

    /** A place on the display as whoever reads it sees it, from 0 at the top left to 1. */
    private record Spot(double x, double y) {
        private static final int BLOCK = 16;

        static Spot of(Direction side, BlockPos pos, Vec3 location) {
            Vec3 hit = location.subtract(Vec3.atLowerCornerOf(pos));
            return switch (side) {
                case DOWN -> new Spot(hit.x, 1 - hit.z);
                case UP -> new Spot(hit.x, hit.z);
                case NORTH -> new Spot(1 - hit.x, 1 - hit.y);
                case SOUTH -> new Spot(hit.x, 1 - hit.y);
                case WEST -> new Spot(hit.z, 1 - hit.y);
                case EAST -> new Spot(1 - hit.z, 1 - hit.y);
            };
        }

        private static boolean isBetween(double position, int from, int to) {
            return position * BLOCK >= from && position * BLOCK <= to;
        }

        boolean isOnDisplay() {
            return isBetween(x, 2, 14) && isBetween(y, 2, 4);
        }

        /** The row of a button, or -1 if there is none. */
        int buttonRow() {
            if (!isMinus() && !isBetween(x, 12, 14)) return -1;
            for (int row = 0; row < SensorProcess.BUTTON_ROWS; row++) if (isBetween(y, 6 + 3 * row, 8 + 3 * row)) return row;
            return -1;
        }

        boolean isMinus() {
            return isBetween(x, 9, 11);
        }
    }

    /** The whole front reacts to clicks, so that nobody puts a block there who only missed a button. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return click(state, level, pos, hit) ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static boolean click(BlockState state, Level level, BlockPos pos, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING)) return false;
        Spot spot = Spot.of(hit.getDirection(), pos, hit.getLocation());
        if (!level.isClientSide && spot.buttonRow() >= 0 && level.getBlockEntity(pos) instanceof SensorBlockEntity sensor) {
            sensor.press(spot.buttonRow(), !spot.isMinus());
        }
        return true;
    }

    /** An empty hand gets here after {@link #useItemOn} has said no, which only happens on the other sides. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof SensorBlockEntity sensor)) return 0;
        BlockState state = level.getBlockState(pos);
        if (tool == ToolTypes.WRENCH || tool == ToolTypes.MONKEY_WRENCH) {
            Direction side = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
            if (tool == ToolTypes.MONKEY_WRENCH && side == state.getValue(FACING)) return 0;
            level.setBlock(pos, tool == ToolTypes.WRENCH ? facing(state, side) : state.setValue(MEASURED_SIDE, side), Block.UPDATE_ALL);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.SOFT_HAMMER) {
            sensor.reset();
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.SCREWDRIVER) return 0;
        // As in the original, every side counts as if it had the display and the buttons.
        Spot spot = Spot.of(context.getClickedFace(), pos, context.getClickLocation());
        if (spot.isOnDisplay()) {
            sensor.toggleHexadecimal();
        } else if (spot.buttonRow() >= 0) {
            int values = sensor.changeAveraging(spot.buttonRow(), !spot.isMinus());
            if (values == 1) ToolTarget.tell(context, "sensor.no_average");
            else ToolTarget.tell(context, "sensor.average", values);
            return SMALL_EFFORT;
        } else {
            sensor.nextMode();
        }
        return Hammerable.NORMAL_EFFORT;
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line(type.path(), ChatFormatting.AQUA));
        lines.add(line("click", ChatFormatting.GOLD));
        for (String key : new String[] {"buttons", "display", "modes", "monkey_wrench", "wrench", "soft_hammer"}) lines.add(line(key, ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.sensor." + key).withStyle(color);
    }
}
