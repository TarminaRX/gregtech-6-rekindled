package gregtech.machine.electric;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.steam.SteamEngineBlock;
import gregtech.machine.storage.CoverLimits;
import gregtech.registry.GTElectric;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Takes electricity or flux from behind and strikes whatever is in front of it. A screwdriver sets how hard. */
public final class ElectricEngineBlock extends MachineBlock implements ToolTarget, ElectricPort, CoverLimits {
    public static final DirectionProperty FACING = SteamEngineBlock.FACING;
    /** Part of the state, because its colour shows it and the item keeps it. */
    public static final IntegerProperty SETTING = IntegerProperty.create("setting", 0, ElectricEngineProcess.SETTINGS - 1);
    private static final long EFFORT_OF_A_SCREWDRIVER = 1_000;

    private final EnergyType input;

    public ElectricEngineBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties::noOcclusion);
        input = EnergyType.ofOriginal(definition.parameters().getString("gt.energy.accepted"));
        registerDefaultState(defaultBlockState().setValue(SETTING, ElectricEngineProcess.NORMAL_SETTING));
    }

    /** What it runs on. */
    EnergyType input() {
        return input;
    }

    /** A new engine of this kind, without any energy. */
    public ElectricEngineProcess createProcess() {
        var parameters = definition().parameters();
        return new ElectricEngineProcess(parameters.getLong("gt.input"), parameters.getLong("gt.output"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SETTING);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    public boolean hasTerminal(BlockState state, Direction side) {
        return input == EnergyType.ELECTRICITY && side == state.getValue(FACING).getOpposite();
    }

    /** Only its two ends are wide enough. */
    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricEngineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTElectric.ENGINE_ENTITY.get(),
                (tickLevel, pos, tickState, engine) -> engine.tick());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof ElectricEngineBlockEntity engine)) return 0;
        if (tool == ToolTypes.SCREWDRIVER) level.setBlockAndUpdate(pos, level.getBlockState(pos).cycle(SETTING));
        else if (tool == ToolTypes.MAGNIFYING_GLASS) ToolTarget.tell(context, !engine.isSwitchedOn() ? "engine.stopped" : engine.process().isActive() ? "engine.running" : "engine.ready");
        else return 0;
        ToolTarget.tell(context, "engine.input", engine.process().energyPerTick());
        ToolTarget.tell(context, "engine.output", engine.process().strength());
        return tool == ToolTypes.SCREWDRIVER ? EFFORT_OF_A_SCREWDRIVER : LOOKING;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SteamEngineBlock.platesAlong(state.getValue(FACING).getAxis());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addEngine(input, createProcess(), lines);
    }
}
