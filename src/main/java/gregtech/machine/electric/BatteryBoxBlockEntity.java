package gregtech.machine.electric;

import gregtech.cover.Adjustable;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.CustomNames;
import gregtech.machine.AutomationAccess;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.rotation.EnergyNeighbours;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Connects a {@link BatteryBoxProcess} to the world and to the batteries in its slots. */
public final class BatteryBoxBlockEntity extends MachineBlockEntity
        implements BatteryBoxProcess.Surroundings, EnergyReceiver, MenuProvider, Adjustable, Switchable {
    private static final int TICKS_BETWEEN_LOOKS = 20;
    private static final int TICKS_PER_SECOND = 20;
    private static final int ONE_IN_EACH_SLOT = 1;

    /** One slot of it. */
    private final class Cell implements BatteryBoxProcess.Battery {
        private final int slot;

        Cell(int slot) {
            this.slot = slot;
        }

        private ItemStack stack() {
            return inventory().getStackInSlot(slot);
        }

        @Override
        public boolean fits() {
            return stack().getItem() instanceof EnergyItem item && item.fits(stack(), input, voltage);
        }

        @Override
        public boolean canCharge() {
            return stack().getItem() instanceof EnergyItem item && item.canCharge(stack(), input, voltage);
        }

        @Override
        public long insert(long packets) {
            return stack().getItem() instanceof EnergyItem item ? item.insert(stack(), input, voltage, packets, false) : 0;
        }

        @Override
        public long extract(long packets) {
            return stack().getItem() instanceof EnergyItem item ? item.extract(stack(), input, voltage, packets, false) : 0;
        }
    }

    private final EnergyType input;
    private final EnergyType output;
    private final long voltage;
    private final BatteryBoxProcess process;
    private final List<BatteryBoxProcess.Battery> cells = new ArrayList<>();
    private final EnergyNeighbours neighbours = new EnergyNeighbours(this);
    private final IItemHandler automation;
    private boolean batteriesChanged = true;
    private long ticks;
    private final MachineHazards hazards = new MachineHazards();
    private int setting;
    private boolean switchedOff;

    public BatteryBoxBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.BATTERY_BOX_ENTITY.get(), pos, state, ((BatteryBoxBlock) state.getBlock()).slots(), 0, ONE_IN_EACH_SLOT);
        BatteryBoxBlock block = (BatteryBoxBlock) state.getBlock();
        input = block.input();
        output = block.output();
        voltage = block.voltage();
        process = block.createProcess();
        for (int slot = 0; slot < block.slots(); slot++) cells.add(new Cell(slot));
        automation = new AutomationAccess(inventory(), (slot, stack) -> block.takesFromPipes(stack), slot -> true);
    }

    public BatteryBoxProcess process() {
        return process;
    }

    private Direction front() {
        return getBlockState().getValue(BatteryBoxBlock.FACING);
    }

    void tick() {
        ticks++;
        // All boxes do this in the same tick, as in the original, where the charge of an item was slow to change.
        if (level.getGameTime() % TICKS_PER_SECOND == 1) balance();
        if (batteriesChanged) {
            batteriesChanged = false;
            process.count(cells);
        }
        process.tick(this);
        if (process.energy() > 0) setChanged();
        if (ticks % TICKS_BETWEEN_LOOKS == 0) {
            BlockState shown = ((BatteryBoxBlock) getBlockState().getBlock()).show(getBlockState(), process.activity(), isEmpty());
            if (shown != getBlockState()) level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        hazards.check(this, ticks, List.of(input, output), MachineHazards.Proofing.NONE);
    }

    private void balance() {
        process.balance(cells);
        boolean hadChanged = batteriesChanged;
        for (int slot = 0; slot < cells.size(); slot++) {
            ItemStack stack = inventory().getStackInSlot(slot);
            if (!(stack.getItem() instanceof EnergyItem item)) continue;
            ItemStack left = item.whatIsLeft(stack);
            if (left != stack) inventory().setStackInSlot(slot, left);
        }
        // As in the original, a power cell that has just run dry still counts, or its last energy would never get out.
        batteriesChanged = hadChanged;
    }

    private boolean isEmpty() {
        for (int slot = 0; slot < cells.size(); slot++) if (!inventory().getStackInSlot(slot).isEmpty()) return false;
        return true;
    }

    @Override
    protected void onInventoryChanged() {
        super.onInventoryChanged();
        batteriesChanged = true;
    }

    /** From every side, and only batteries. What is in there can always be taken out, however full it is. */
    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return automation;
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == null || side == front() ? null : this;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != input) return 0;
        // Its next tick remembers to save it. Doing that for every packet would cost more than the wires do.
        return process.insert(packetSize, packets, simulate, this);
    }

    /** Also while there is nothing in it that could be charged, so that wires can be attached first. */
    @Override
    public boolean takes(EnergyType type) {
        return type == input;
    }

    @Override
    public long emit(long size, long packets) {
        return switchedOff ? 0 : neighbours.insert(front(), output, size, packets);
    }

    @Override
    public void overcharge() {
        level.playSound(null, worldPosition, OverchargeSounds.of(input), SoundSource.BLOCKS, 1, 1);
        // Only how much it stands is known here, which is less than what came.
        MachineHazards.overcharge(level, worldPosition, process.input().maximum() + 1, input);
    }

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** One that is off gives nothing, but can still be charged. */
    @Override
    public void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    /** A selector cover says how many amperes it gives at most. */
    @Override
    public void adjust(int setting) {
        if (this.setting == setting) return;
        this.setting = setting;
        process.limit(setting);
        setChanged();
    }

    @Override
    public int setting() {
        return setting;
    }

    @Override
    public Component getDisplayName() {
        return CustomNames.of(this, getBlockState().getBlock().getName());
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new BatteryBoxMenu(id, playerInventory, this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.forget();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        if (setting != 0) tag.putInt("setting", setting);
        if (switchedOff) tag.putBoolean("switched_off", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        setting = tag.getInt("setting");
        process.limit(setting);
        switchedOff = tag.getBoolean("switched_off");
        batteriesChanged = true;
    }
}
