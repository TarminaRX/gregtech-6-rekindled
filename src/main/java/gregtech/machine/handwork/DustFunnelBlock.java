package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTHandwork;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/** Turns dust of any size into dust of one size. A monkey wrench chooses which, and so how wide the pipe below is. */
public final class DustFunnelBlock extends HandworkBlock {
    /** Which of {@link #sizes} comes out. */
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 4);

    private static final long TAKING_OUT = 10;

    public DustFunnelBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(SIZE, 0));
    }

    /** From blocks to the smallest piles. */
    static List<MaterialForm> sizes() {
        return Stream.of("blockDust", "dust", "dustSmall", "dustTiny", "dustDiv72").map(MaterialCatalog.get()::form).toList();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE);
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.line("usage.dust_funnel"), GTHandwork.line("click_top"), GTHandwork.line("pincers"),
                GTHandwork.line("monkey_wrench"), GTHandwork.line("magnifying_glass"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DustFunnelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTHandwork.DUST_FUNNEL_ENTITY.get(), (tickLevel, pos, tickState, funnel) -> funnel.tick());
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return Shapes.block();
    }

    @Override
    public boolean takesCovers() {
        return true;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return side == Direction.UP;
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (hit.getDirection() == Direction.UP && level.getBlockEntity(pos) instanceof DustFunnelBlockEntity funnel) funnel.pourIn(hand);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        onNeighborChange(state, level, pos, neighbourPos);
    }

    /** Inventories above and below tell when something in them changes. */
    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbour) {
        if (neighbour.getX() == pos.getX() && neighbour.getZ() == pos.getZ() && level.getBlockEntity(pos) instanceof DustFunnelBlockEntity funnel) funnel.lookAround();
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof DustFunnelBlockEntity funnel)) return 0;
        if (tool == ToolTypes.PINCERS) {
            funnel.dropRest();
            return TAKING_OUT;
        }
        if (tool == ToolTypes.MONKEY_WRENCH) {
            boolean sneaks = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
            int size = Math.floorMod(state.getValue(SIZE) + (sneaks ? -1 : 1), sizes().size());
            level.setBlockAndUpdate(pos, state.setValue(SIZE, size));
            funnel.lookAround();
            tellSize(context, size);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.MAGNIFYING_GLASS) {
            tellSize(context, state.getValue(SIZE));
            if (funnel.material() != null) ToolTarget.tell(context, "dust_funnel.contents", funnel.material().displayName());
            return LOOKING;
        }
        return 0;
    }

    private static void tellSize(UseOnContext context, int size) {
        ToolTarget.tell(context, "dust_funnel.size", sizes().get(size).displayName());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return super.getDrops(state, params).stream().map(stack -> StatefulDrops.remember(stack, state, SIZE)).toList();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return StatefulDrops.remember(super.getCloneItemStack(state, target, level, pos, player), state, SIZE);
    }
}
