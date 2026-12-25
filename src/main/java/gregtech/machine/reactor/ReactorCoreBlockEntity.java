package gregtech.machine.reactor;

import gregtech.cover.CoverAccess;
import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.machine.AutomationAccess;
import gregtech.machine.HeatDamage;
import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.machine.reactor.ReactorProcess.Neighbour;
import gregtech.machine.reactor.ReactorProcess.Side;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTFluids;
import gregtech.registry.GTReactors;
import gregtech.tool.GeigerCounterItem;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** Connects a {@link ReactorProcess} to the world: rods as items, coolant, radiation and what tools and covers do. */
public class ReactorCoreBlockEntity extends BlockEntity implements Switchable, MachineStatus, FittingAccess {
    private static final int RADIATION_TICK = 10;
    private static final int RADIATION_RANGE = 200;
    private static final int MELTDOWN_RANGE = 500;
    private static final int MELTDOWN_FACTOR = 2;
    private static final int CONTACT_HEAT = 5;
    private static final int CONTACT_RADIATION = 3;

    private final ReactorProcess process;
    /** The items that the rods came from, with whatever else they carry. The process knows what has become of them. */
    private final ItemStack[] stacks;
    private final IItemHandler rods = new Rods();
    private final IItemHandler automation;
    private final IFluidHandler tanks = new Tanks(false);
    private final IFluidHandler fittings = new Tanks(true);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, @Nullable Direction>> pipes = new EnumMap<>(Direction.class);
    /** What clients were told last. */
    private int[] shown = {};

    public ReactorCoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        process = new ReactorProcess(((ReactorCoreBlock) state.getBlock()).slots(), RodTypes::get);
        stacks = new ItemStack[process.slots()];
        Arrays.fill(stacks, ItemStack.EMPTY);
        automation = new AutomationAccess(rods, (slot, stack) -> process.isOff(slot), process::isOff);
    }

    public final ReactorProcess process() {
        return process;
    }

    // Ticks

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) ReactorTicker.add(server, this);
    }

    /** The tick of the block itself. Its rods work later, see {@link ReactorTicker}. */
    final void moveFluids() {
        Direction front = getBlockState().getValue(ReactorCoreBlock.FACING);
        Direction second = getBlockState().getValue(ReactorCoreBlock.SECOND_FACING);
        long tooMuch = process.coolantAmount() - ReactorProcess.TANK_CAPACITY / 2;
        if (tooMuch > 0 && second != front) {
            process.setCoolant(process.coolant(), process.coolantAmount() - push(second, process.coolant().fluid(), tooMuch));
        }
        if (process.hotFluid() != null) process.setHot(process.hotFluid(), process.hotAmount() - push(front, process.hotFluid(), process.hotAmount()));
    }

    private long push(Direction side, String fluid, long amount) {
        IFluidHandler target = pipes.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK,
                (ServerLevel) level, worldPosition.relative(key), key.getOpposite(), () -> !isRemoved(), () -> {})).getCapability();
        FluidStack offered = stackOf(fluid, amount);
        if (target == null || CoverAccess.isGuarded(this, side) && CoverAccess.blocksFluidOut(this, side, offered)) return 0;
        int moved = target.fill(offered, IFluidHandler.FluidAction.EXECUTE);
        if (moved > 0) setChanged();
        return moved;
    }

    final void sendNeutrons(long time) {
        process.sendNeutrons(time, this::neighbour);
    }

    final void react(long time) {
        boolean meltsDown = process.react(time);
        if (meltsDown) {
            Arrays.fill(stacks, ItemStack.EMPTY);
            play(SoundEvents.GENERIC_EXPLODE.value());
            Radiation.spread((ServerLevel) level, worldPosition, process.radiation() * MELTDOWN_FACTOR, MELTDOWN_RANGE);
        } else if (Math.floorMod(time, ReactorProcess.TICKS_PER_SECOND) == RADIATION_TICK) {
            Radiation.spread((ServerLevel) level, worldPosition, process.radiation(), RADIATION_RANGE);
        }
        if (meltsDown || process.isRunning() || process.energy() > 0) setChanged();
        showChanges();
    }

    /** @param touched the side of the block that was reached */
    record Reached(@Nullable BlockEntity block, Direction touched) {}

    /** The block next to a place, or what an extender there stands for. */
    static Reached reach(Level level, BlockPos pos, Direction side) {
        BlockEntity block = blockAt(level, pos.relative(side));
        Direction touched = side.getOpposite();
        if (!(block instanceof ExtenderBlockEntity extender)) return new Reached(block, touched);
        Direction target = extender.modes().relaysEverything() ? extender.targetOf(touched) : null;
        return target == null ? new Reached(null, touched) : new Reached(blockAt(level, extender.getBlockPos().relative(target)), target.getOpposite());
    }

    private static @Nullable BlockEntity blockAt(Level level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
    }

    private @Nullable Neighbour neighbour(Side side) {
        Reached reached = reach(level, worldPosition, Direction.valueOf(side.name()));
        return reached.block instanceof ReactorCoreBlockEntity core && reached.touched.getAxis().isHorizontal()
                ? new Neighbour(core.process, Side.valueOf(reached.touched.name())) : null;
    }

    final void touch(Entity entity) {
        if (!process.isRunning()) return;
        HeatDamage.apply(entity, CONTACT_HEAT);
        Radiation.apply(entity, CONTACT_RADIATION, 1);
    }

    // Rods

    /** The rod in a slot as it is now, or an empty stack. */
    public final ItemStack rodIn(int slot) {
        Rod rod = process.rod(slot);
        if (rod == null) return ItemStack.EMPTY;
        ReactorRodItem item = GTReactors.rod(rod.type().number()).asItem() instanceof ReactorRodItem found ? found : null;
        // A rod that has become another one starts anew, as in the original.
        ItemStack stack = stacks[slot].is(item) ? stacks[slot].copy() : new ItemStack(item);
        item.setState(stack, rod.state());
        return stack;
    }

    private void setRod(int slot, ItemStack stack) {
        stacks[slot] = stack.copyWithCount(Math.min(1, stack.getCount()));
        process.setRod(slot, stack.getItem() instanceof ReactorRodItem item ? new Rod(item.type(), item.state(stack)) : null);
        setChanged();
        showChanges();
    }

    /** By hand. Whoever does it switches the reactor off. */
    final void putIn(int slot, ItemStack held, Player player) {
        if (!(held.getItem() instanceof ReactorRodItem) || process.rod(slot) != null) return;
        process.setStopped(true);
        setRod(slot, held);
        held.consume(1, player);
        play(SoundEvents.UI_BUTTON_CLICK.value());
    }

    /** By hand, also while it runs. */
    final boolean takeOut(int slot, Player player) {
        ItemStack rod = rodIn(slot);
        if (rod.isEmpty()) return false;
        setRod(slot, ItemStack.EMPTY);
        if (!player.getInventory().add(rod)) Block.popResource(level, worldPosition.above(), rod);
        return true;
    }

    final void dropRods() {
        for (int slot = 0; slot < process.slots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), rodIn(slot));
            process.setRod(slot, null);
        }
    }

    private void play(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    /** Machines get to the slots from above and below, and only while those are off. */
    public final @Nullable IItemHandler itemAccess(@Nullable Direction side) {
        return side == null || side.getAxis().isVertical() ? automation : null;
    }

    private final class Rods implements IItemHandler {
        @Override
        public int getSlots() {
            return process.slots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return rodIn(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack) || process.rod(slot) != null) return stack;
            if (!simulate) setRod(slot, stack);
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;
            ItemStack rod = rodIn(slot);
            if (!simulate && !rod.isEmpty()) setRod(slot, ItemStack.EMPTY);
            return rod;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ReactorRodItem;
        }
    }

    // Tanks

    static FluidStack stackOf(@Nullable String fluid, long amount) {
        return fluid == null || amount <= 0 ? FluidStack.EMPTY : new FluidStack(GTFluids.get(fluid), (int) Math.min(amount, Integer.MAX_VALUE));
    }

    private static @Nullable Coolant coolantIn(FluidStack stack) {
        return GTFluids.definitionOf(stack.getFluid()).map(definition -> Coolant.of(definition.name())).orElse(null);
    }

    public final FluidStack coolant() {
        return process.coolant() == null ? FluidStack.EMPTY : stackOf(process.coolant().fluid(), process.coolantAmount());
    }

    public final FluidStack hotCoolant() {
        return stackOf(process.hotFluid(), process.hotAmount());
    }

    public final IFluidHandler fluidAccess(@Nullable Direction side) {
        return tanks;
    }

    @Override
    public final IFluidHandler fittingFluids(Direction side) {
        return fittings;
    }

    /** Coolant goes in and hot coolant comes out on every side. */
    private final class Tanks implements IFluidHandler {
        /** A tap also gives the cold coolant if there is no hot one. */
        private final boolean givesCoolant;

        Tanks(boolean givesCoolant) {
            this.givesCoolant = givesCoolant;
        }

        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? coolant() : hotCoolant();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? ReactorProcess.TANK_CAPACITY : (int) ReactorProcess.hotCapacity(process.hotFluid());
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && coolantIn(stack) != null;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            Coolant kind = resource.isEmpty() ? null : coolantIn(resource);
            if (kind == null || process.coolant() != null && process.coolant() != kind) return 0;
            int filled = (int) Math.min(resource.getAmount(), ReactorProcess.TANK_CAPACITY - process.coolantAmount());
            if (filled <= 0 || action.simulate()) return Math.max(0, filled);
            process.setCoolant(kind, process.coolantAmount() + filled);
            setChanged();
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(resource, offered()) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            FluidStack offered = offered();
            if (offered.isEmpty() || maximum <= 0) return FluidStack.EMPTY;
            FluidStack drained = offered.copyWithAmount(Math.min(maximum, offered.getAmount()));
            if (action.execute()) {
                if (process.hotFluid() == null) process.setCoolant(process.coolant(), process.coolantAmount() - drained.getAmount());
                else process.setHot(process.hotFluid(), process.hotAmount() - drained.getAmount());
                setChanged();
            }
            return drained;
        }

        private FluidStack offered() {
            return process.hotFluid() == null && givesCoolant ? coolant() : hotCoolant();
        }
    }

    // Tools and covers

    final long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SOFT_HAMMER) {
            switchOn(process.isStopped());
            tellSwitch(context);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.THERMOMETER) {
            if (process.heatOfLastTick() <= 0) ToolTarget.tell(context, "reactor.no_heat");
            else ToolTarget.tell(context, "reactor.heat", process.heatOfLastTick());
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == GeigerCounterItem.TOOL) {
            if (process.slots() == 1) ToolTarget.tell(context, "reactor.neutrons", process.allNeutrons());
            else ToolTarget.tell(context, "reactor.neutrons_each", process.neutrons(0), process.neutrons(1), process.neutrons(2), process.neutrons(3));
            tellSwitch(context);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, "reactor.input", describe(coolant()));
        ToolTarget.tell(context, "reactor.output", describe(hotCoolant()));
        tellSwitch(context);
        return ToolTarget.LOOKING;
    }

    private static Component describe(FluidStack fluid) {
        if (fluid.isEmpty()) return Component.translatable("message.gregtech.reactor.empty");
        return Component.translatable("message.gregtech.reactor.contents", String.format("%,d", fluid.getAmount()), fluid.getHoverName(),
                Component.translatable(GTFluids.isGas(fluid) ? "tooltip.gregtech.tank.gaseous" : "tooltip.gregtech.tank.liquid"));
    }

    private void tellSwitch(UseOnContext context) {
        ToolTarget.tell(context, process.isStopped() ? "reactor.off" : "reactor.on");
    }

    @Override
    public final boolean isSwitchedOn() {
        return !process.isStopped();
    }

    @Override
    public final void switchOn(boolean on) {
        if (process.isStopped() != on) return;
        process.setStopped(!on);
        setChanged();
    }

    @Override
    public final boolean couldWork() {
        return process.isRunning();
    }

    @Override
    public final boolean isWorking() {
        return process.isRunning();
    }

    @Override
    public final boolean hasSucceeded() {
        return false;
    }

    /** It has no jobs that could be done. */
    @Override
    public final int answers() {
        return 3;
    }

    // Saving and showing

    /** Tells clients if it looks different now: other rods or coolant, or something was switched. */
    private void showChanges() {
        int[] look = new int[process.slots() + 1];
        for (int slot = 0; slot < process.slots(); slot++) {
            Rod rod = process.rod(slot);
            look[slot] = rod == null ? 0 : process.isActive(slot) ? rod.type().number() : -rod.type().number();
        }
        look[process.slots()] = process.coolant() == null ? 0 : 1 + process.coolant().ordinal();
        if (Arrays.equals(look, shown)) return;
        shown = look;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public final CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public final ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected final void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int slot = 0; slot < process.slots(); slot++) {
            ItemStack rod = rodIn(slot);
            if (!rod.isEmpty()) tag.put("rod" + slot, rod.save(registries));
        }
        tag.putIntArray("neutrons", process.savedNeutrons());
        tag.putIntArray("last_neutrons", process.savedLastNeutrons());
        tag.putLong("energy", process.energy());
        tag.putBoolean("running", process.isRunning());
        tag.putBoolean("stopped", process.isStopped());
        tag.putInt("mode", process.mode());
        if (process.coolant() != null) tag.putString("coolant", process.coolant().fluid());
        tag.putLong("coolant_amount", process.coolantAmount());
        if (process.hotFluid() != null) tag.putString("hot_coolant", process.hotFluid());
        tag.putLong("hot_coolant_amount", process.hotAmount());
    }

    @Override
    protected final void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int slot = 0; slot < process.slots(); slot++) {
            ItemStack rod = ItemStack.parseOptional(registries, tag.getCompound("rod" + slot));
            stacks[slot] = rod;
            process.setRod(slot, rod.getItem() instanceof ReactorRodItem item ? new Rod(item.type(), item.state(rod)) : null);
        }
        process.load(tag.getIntArray("neutrons"), tag.getIntArray("last_neutrons"), tag.getLong("energy"), tag.getBoolean("running"));
        process.setStopped(tag.getBoolean("stopped"));
        process.setMode(tag.getInt("mode"));
        process.setCoolant(Coolant.of(tag.getString("coolant")), tag.getLong("coolant_amount"));
        // Whatever is not a hot coolant would make the game stop later.
        String hot = tag.getString("hot_coolant");
        boolean isKnown = Arrays.stream(Coolant.values()).anyMatch(coolant -> coolant.hotFluid().equals(hot));
        process.setHot(isKnown ? hot : null, tag.getLong("hot_coolant_amount"));
    }
}
