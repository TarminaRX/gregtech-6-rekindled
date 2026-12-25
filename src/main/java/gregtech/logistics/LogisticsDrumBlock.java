package gregtech.logistics;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTFluids;
import gregtech.registry.GTLogistics;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * A drum that is a part of the logistics network and stores fluids for it. It works like other drums, but cannot be
 * sealed, holds everything but power conductors, and never forgets which fluid it is for.
 */
public final class LogisticsDrumBlock extends Block implements EntityBlock, ToolTarget {
    private final MachineDefinition definition;
    private final int color;
    private final int capacity;
    private final long meltingPoint;

    public LogisticsDrumBlock(MachineDefinition definition) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.BLOCK));
        this.definition = definition;
        this.color = definition.parameters().getInt("gt.color");
        this.capacity = Math.toIntExact(definition.parameters().getLong("gt.tankcap"));
        this.meltingPoint = definition.parameters().getLong("gt.capacity.hu");
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return color;
    }

    public int capacity() {
        return capacity;
    }

    /** The first temperature in Kelvin that is too much. */
    public long meltingPoint() {
        return meltingPoint;
    }

    static long temperatureOf(FluidStack fluid) {
        return fluid.getFluidType().getTemperature(fluid);
    }

    /** One in the world takes everything, and then reacts to it. */
    boolean holds(FluidStack fluid) {
        return !GTFluids.is(fluid.getFluid(), "POWER_CONDUCTING") && temperatureOf(fluid) < meltingPoint;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogisticsDrumBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != GTLogistics.DRUM_ENTITY.get()) return null;
        return (tickLevel, pos, tickState, drum) -> ((LogisticsDrumBlockEntity) drum).tick(tickLevel, pos);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LogisticsDrumBlockEntity drum ? drum.useTool(tool, context) : 0;
    }
}
