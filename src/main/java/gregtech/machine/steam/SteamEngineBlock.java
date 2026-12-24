package gregtech.machine.steam;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTSteamMachines;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Takes in steam from behind and strikes whatever is in front of it. It can face in all six directions. */
public final class SteamEngineBlock extends MachineBlock implements ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    /** Looking further down or up than this places it upright. */
    private static final float STEEP = 65;
    /** Only the plates at its front and back hold anything. */
    private static final VoxelShape PLATES_ALONG_X = Shapes.or(box(0, 0, 0, 2, 16, 16), box(14, 0, 0, 16, 16, 16));
    private static final VoxelShape PLATES_ALONG_Y = Shapes.or(box(0, 0, 0, 16, 2, 16), box(0, 14, 0, 16, 16, 16));
    private static final VoxelShape PLATES_ALONG_Z = Shapes.or(box(0, 0, 0, 16, 16, 2), box(0, 0, 14, 16, 16, 16));

    public SteamEngineBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties::noOcclusion);
    }

    /** A new engine of this kind, cold and empty. */
    public EngineProcess createProcess() {
        var parameters = definition().parameters();
        return new EngineProcess(parameters.getLong("gt.output"), parameters.getLong("gt.capacity"), parameters.getInt("gt.eff"));
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    /** The front turns towards the player, also if they look down or up. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        float pitch = context.getPlayer() == null ? 0 : context.getPlayer().getXRot();
        if (pitch >= STEEP) return defaultBlockState().setValue(FACING, Direction.UP);
        if (pitch <= -STEEP) return defaultBlockState().setValue(FACING, Direction.DOWN);
        return super.getStateForPlacement(context);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamEngineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTSteamMachines.STEAM_ENGINE_ENTITY.get(),
                (tickLevel, pos, tickState, engine) -> engine.tick(tickLevel, pos));
    }

    /** A soft hammer stops it, or starts it again after it has overheated. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SteamEngineBlockEntity engine)) return 0;
        if (tool == ToolTypes.SOFT_HAMMER) {
            engine.toggle();
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        String state = engine.process().isStopped() ? "stopped" : engine.process().isActive() ? "running" : "ready";
        ToolTarget.tell(context, "engine." + state);
        return LOOKING;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return switch (state.getValue(FACING).getAxis()) {
            case X -> PLATES_ALONG_X;
            case Y -> PLATES_ALONG_Y;
            case Z -> PLATES_ALONG_Z;
        };
    }
}
