package gregtech.logistics;

import gregtech.machine.FireSpreader;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTFluids;
import gregtech.registry.GTLogistics;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

/** The contents of a logistics drum, and what they do. */
public final class LogisticsDrumBlockEntity extends BlockEntity implements LogisticsStorage {
    private static final String CONTENTS_TAG = "contents";
    private static final long EMPTY_TEMPERATURE = 293;

    private DrumContents contents = DrumContents.EMPTY;
    private final DrumTank tank;

    public LogisticsDrumBlockEntity(BlockPos pos, BlockState state) {
        super(GTLogistics.DRUM_ENTITY.get(), pos, state);
        tank = new DrumTank(block().capacity(), fluid -> true) {
            @Override
            DrumContents contents() {
                return contents;
            }

            @Override
            void setContents(DrumContents newContents) {
                set(newContents);
            }
        };
    }

    private LogisticsDrumBlock block() {
        return (LogisticsDrumBlock) getBlockState().getBlock();
    }

    private void set(DrumContents newContents) {
        contents = newContents;
        setChanged();
    }

    public DrumContents contents() {
        return contents;
    }

    public IFluidHandler tank() {
        return tank;
    }

    // Logistics

    @Override
    public boolean connectsToLogistics(Direction side) {
        return true;
    }

    @Override
    public Priority fluidPriority() {
        return contents.kind().isEmpty() ? Priority.GENERIC : Priority.SEMI_FILTERED;
    }

    /** What is in it, or was. */
    @Override
    public Fluid fluidFilter() {
        return contents.kind().getFluid();
    }

    // Working

    void tick(Level level, BlockPos pos) {
        if (!contents.hasFluid()) return;
        FluidStack fluid = contents.fluid();
        if (LogisticsDrumBlock.temperatureOf(fluid) >= block().meltingPoint()) {
            set(contents.withAmount(0));
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
            FireSpreader.lightAllSides(level, pos);
        } else if (!block().holds(fluid)) {
            level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
            set(contents.withAmount(0));
        } else if (contents.autoOutput()) {
            fillNeighbours(level, pos, fluid);
        }
    }

    /** Gas goes both ways, other light fluids go up and everything else goes down. */
    private void fillNeighbours(Level level, BlockPos pos, FluidStack fluid) {
        List<Direction> sides = GTFluids.isGas(fluid) ? List.of(Direction.DOWN, Direction.UP)
                : List.of(fluid.getFluidType().getDensity(fluid) < 0 ? Direction.UP : Direction.DOWN);
        for (Direction side : sides) {
            IFluidHandler neighbour = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(side), side.getOpposite());
            if (neighbour != null) FluidUtil.tryFluidTransfer(neighbour, tank, Integer.MAX_VALUE, true);
        }
    }

    long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SOFT_HAMMER) {
            // The only way to make it forget what it was for.
            if (!contents.hasFluid()) set(DrumContents.EMPTY);
        } else if (tool == ToolTypes.WRENCH || tool == ToolTypes.MONKEY_WRENCH) {
            set(contents.withAutoOutput(!contents.autoOutput()));
            tellAutoOutput(context);
        } else if (tool == ToolTypes.THERMOMETER) {
            return ToolTarget.tellTemperature(context, contents.hasFluid() ? LogisticsDrumBlock.temperatureOf(contents.fluid()) : EMPTY_TEMPERATURE);
        } else if (tool == ToolTypes.MAGNIFYING_GLASS) {
            tellAutoOutput(context);
            ToolTarget.tell(context, LargeTank.describe(contents.kind().copy(), contents.amount(), block().capacity()));
            return ToolTarget.LOOKING;
        } else {
            return 0;
        }
        return Hammerable.NORMAL_EFFORT;
    }

    private void tellAutoOutput(UseOnContext context) {
        ToolTarget.tell(context, contents.autoOutput() ? "barrel.auto_output" : "barrel.no_auto_output");
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(CONTENTS_TAG, DrumContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        contents = DrumContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(CONTENTS_TAG)).result().orElse(DrumContents.EMPTY);
    }

    /** One that has never been used carries nothing as an item, so that it stacks. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!contents.equals(DrumContents.EMPTY)) components.set(GTLogistics.DRUM_CONTENTS, contents);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        contents = components.getOrDefault(GTLogistics.DRUM_CONTENTS, DrumContents.EMPTY);
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(CONTENTS_TAG);
    }
}
