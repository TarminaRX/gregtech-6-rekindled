package gregtech.machine.tank;

import gregtech.cover.Gauge;
import gregtech.cover.ProgressSource;
import gregtech.machine.FireSpreader;
import gregtech.recipe.FermenterRecipes;
import gregtech.recipe.FermenterRecipes.Fermenting;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.tool.Hammerable;
import gregtech.tool.Plungeable;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** The contents of a barrel, what they do to it, and what happens to them while it is sealed. */
public final class BarrelBlockEntity extends BlockEntity implements Plungeable, ProgressSource {
    private static final String CONTENTS_TAG = "contents";
    private static final long NOT_FERMENTING = 0;
    private static final long EMPTY_TEMPERATURE = 293;

    private final LargeTank tank;
    private boolean autoOutput;
    private boolean sealed;
    private long sealedTicks;
    /** When the contents will be ready. Worked out again after loading. */
    private long ticksUntilReady = NOT_FERMENTING;

    public BarrelBlockEntity(BlockPos pos, BlockState state) {
        super(GTTanks.BARREL_ENTITY.get(), pos, state);
        tank = new LargeTank(block().capacity(), this::setChanged);
    }

    private BarrelBlock block() {
        return (BarrelBlock) getBlockState().getBlock();
    }

    public BarrelContents contents() {
        return BarrelContents.of(tank, autoOutput, sealed, sealedTicks);
    }

    private void setContents(BarrelContents contents) {
        contents.putInto(tank);
        autoOutput = contents.autoOutput();
        sealed = contents.sealed();
        sealedTicks = contents.sealedTicks();
        ticksUntilReady = NOT_FERMENTING;
    }

    /** Takes and gives any fluid from all sides, but only while it is open. */
    public @Nullable IFluidHandler fluidAccess(@Nullable Direction side) {
        return sealed ? null : tank;
    }

    void tick(Level level, BlockPos pos) {
        if (tank.isEmpty()) return;
        FluidStack fluid = tank.contents();
        switch (block().reactionTo(fluid)) {
            case MELTDOWN -> meltDown(level, pos, fluid);
            case DISSOLVE -> {
                fizz(level, pos);
                tank.empty();
                level.removeBlock(pos, false);
            }
            case ESCAPE -> {
                fizz(level, pos);
                tank.empty();
            }
            case NONE -> {
                if (sealed) ferment(fluid);
                else if (autoOutput) fillNeighbours(level, pos, fluid);
            }
        }
    }

    private static void fizz(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
    }

    /** A bucket of lava stays behind. Anything else that hot just leaves fire. */
    private void meltDown(Level level, BlockPos pos, FluidStack fluid) {
        boolean leavesLava = fluid.is(Fluids.LAVA) && fluid.getAmount() >= FluidType.BUCKET_VOLUME;
        tank.empty();
        level.setBlockAndUpdate(pos, leavesLava ? Blocks.LAVA.defaultBlockState() : BaseFireBlock.getState(level, pos));
        FireSpreader.lightAllSides(level, pos);
    }

    /** How far the contents have fermented. */
    @Override
    public Gauge progress() {
        return new Gauge(sealedTicks, Math.max(NOT_FERMENTING, ticksUntilReady));
    }

    private void ferment(FluidStack fluid) {
        Optional<Fermenting> recipe = FermenterRecipes.find(fluid);
        if (recipe.isEmpty()) {
            sealedTicks = 0;
            ticksUntilReady = NOT_FERMENTING;
        } else if (ticksUntilReady <= NOT_FERMENTING) {
            // As in the original, finding out what to do takes a tick of its own.
            ticksUntilReady = recipe.get().ticksFor(tank.amount());
        } else if (sealedTicks < ticksUntilReady) {
            sealedTicks++;
        } else {
            tank.set(new FluidStack(recipe.get().output(), 1), recipe.get().resultOf(tank.amount()));
            sealedTicks = 0;
            ticksUntilReady = NOT_FERMENTING;
        }
        setChanged();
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

    /** Also works through a seal, but then the contents have to start again. */
    @Override
    public long plunge() {
        sealedTicks = 0;
        ticksUntilReady = NOT_FERMENTING;
        return tank.drain(FluidType.BUCKET_VOLUME, FluidAction.EXECUTE).getAmount();
    }

    long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SOFT_HAMMER) {
            toggleSeal(context);
        } else if (tool == ToolTypes.WRENCH || tool == ToolTypes.MONKEY_WRENCH) {
            autoOutput = !autoOutput;
            setChanged();
            tellAutoOutput(context);
        } else if (tool == ToolTypes.THERMOMETER) {
            return ToolTarget.tellTemperature(context, tank.isEmpty() ? EMPTY_TEMPERATURE : FluidLimits.temperatureOf(tank.contents()));
        } else if (tool == ToolTypes.MAGNIFYING_GLASS) {
            tellAutoOutput(context);
            ToolTarget.tell(context, LargeTank.describe(tank.contents(), tank.amount(), tank.capacity()));
            if (sealed && !tank.isEmpty()) {
                if (ticksUntilReady > NOT_FERMENTING) ToolTarget.tell(context, "barrel.fermenting", sealedTicks, ticksUntilReady);
                else ToolTarget.tell(context, "barrel.sealed");
            }
            return ToolTarget.LOOKING;
        } else {
            return 0;
        }
        return Hammerable.NORMAL_EFFORT;
    }

    /** There is no point in sealing an empty barrel, so hitting one resets it instead. */
    private void toggleSeal(UseOnContext context) {
        if (tank.isEmpty()) {
            autoOutput = false;
            sealed = false;
        } else {
            sealed = !sealed;
            ToolTarget.tell(context, sealed ? "barrel.sealed" : "barrel.open");
        }
        // Pipes have to notice whether they can use the tank.
        invalidateCapabilities();
        sealedTicks = 0;
        ticksUntilReady = NOT_FERMENTING;
        setChanged();
    }

    private void tellAutoOutput(UseOnContext context) {
        ToolTarget.tell(context, autoOutput ? "barrel.auto_output" : "barrel.no_auto_output");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(CONTENTS_TAG, BarrelContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents()).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        setContents(BarrelContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(CONTENTS_TAG))
                .result().orElse(BarrelContents.EMPTY));
    }

    /** An ordinary empty barrel carries nothing as an item, so that it stacks. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        BarrelContents contents = contents();
        if (!contents.equals(BarrelContents.EMPTY)) components.set(GTDataComponents.BARREL_CONTENTS, contents);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        setContents(components.getOrDefault(GTDataComponents.BARREL_CONTENTS, BarrelContents.EMPTY));
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(CONTENTS_TAG);
    }
}
