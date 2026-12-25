package gregtech.machine.electric;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyType;
import gregtech.energy.LightPort;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.ConverterBlock;
import gregtech.machine.rotation.ConverterProcess;
import gregtech.machine.rotation.RecentActivity;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTElectric;
import gregtech.tool.ToolProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A machine that turns electricity into something else, or the other way round. Its {@link ConverterKind} says how. */
public abstract class ElectricConverterBlock extends ConverterBlock implements ElectricPort, LightPort {
    /** One way for energy to leave. */
    record Outlet(Sides sides, EnergyType type) {}

    private final ConverterKind kind;
    private final EnergyType input;
    private final List<Outlet> outlets;

    protected ElectricConverterBlock(ConverterKind kind, MachineDefinition definition) {
        super(definition);
        this.kind = kind;
        this.input = type("gt.energy.accepted");
        EnergyType output = type("gt.energy.emitted");
        this.outlets = kind.outputs().stream().map(sides -> new Outlet(sides,
                sides != kind.outputs().getFirst() && definition.parameters().contains("gt.energy.emitted.2")
                        ? type("gt.energy.emitted.2") : output)).toList();
    }

    private EnergyType type(String parameter) {
        return EnergyType.ofOriginal(definition().parameters().getString(parameter));
    }

    public final ConverterKind kind() {
        return kind;
    }

    final EnergyType input() {
        return input;
    }

    final List<Outlet> outlets() {
        return outlets;
    }

    /** A new one of this kind, without any energy. */
    public final ConverterProcess createProcess() {
        var parameters = definition().parameters();
        long packets = parameters.contains("gt.multiplier") ? parameters.getLong("gt.multiplier") : 1;
        return new ConverterProcess(parameters.getLong("gt.input"), parameters.getLong("gt.output"), packets,
                new ConverterProcess.Rules(parameters.getBoolean("gt.wasteenergy"), input == EnergyType.ELECTRICITY || input == EnergyType.FLUX,
                        outlets.getFirst().type().addsUpFromSmallPackets()));
    }

    /** The state that shows what it does. */
    abstract BlockState show(BlockState state, RecentActivity activity, ElectricConverterBlockEntity converter);

    /** Whether anything moves in there, going by what clients see. */
    abstract boolean looksActive(BlockState state);

    @Override
    public final boolean hasShaft(BlockState state, Direction side) {
        return uses(EnergyType.ROTATION, state, side);
    }

    @Override
    public final boolean hasTerminal(BlockState state, Direction side) {
        return uses(EnergyType.ELECTRICITY, state, side);
    }

    @Override
    public final boolean shines(BlockState state, Direction side) {
        return gives(EnergyType.LIGHT, state.getValue(FACING), side);
    }

    private boolean gives(EnergyType type, Direction facing, Direction side) {
        return outlets.stream().anyMatch(outlet -> outlet.type == type && outlet.sides.contains(facing, side));
    }

    /** Whether anything on this side has to do with flux. */
    final boolean usesFlux(BlockState state, Direction side) {
        return uses(EnergyType.FLUX, state, side);
    }

    private boolean uses(EnergyType type, BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return input == type && kind.input().contains(facing, side)
                || gives(type, facing, side);
    }

    @Override
    public final BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricConverterBlockEntity(pos, state);
    }

    @Override
    public final <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide) {
            return createTickerHelper(type, GTElectric.CONVERTER_ENTITY.get(), (tickLevel, pos, tickState, converter) -> converter.tick());
        }
        // Only those with a shaft can be heard.
        if (input != EnergyType.ROTATION && outlets.getFirst().type != EnergyType.ROTATION) return null;
        return createTickerHelper(type, GTElectric.CONVERTER_ENTITY.get(), (tickLevel, pos, tickState, converter) -> {
            if (looksActive(tickState)) RotatingBlockEntity.rattle(tickLevel, pos, RotatingBlockEntity.MACHINE_VOLUME);
        });
    }

    /** Nothing but its front can be set on most of them, and a wrench does that. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addConverter(this, lines);
    }
}
