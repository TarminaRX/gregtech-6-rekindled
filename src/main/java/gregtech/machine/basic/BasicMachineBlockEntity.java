package gregtech.machine.basic;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.AutomationAccess;
import gregtech.machine.ItemMover;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.RelativeSide;
import gregtech.machine.processing.MachineProcess;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMap;
import gregtech.registry.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Runs a basic machine: looks for recipes, puts energy into them and delivers the results.
 *
 * <p>To save time it only looks for recipes when something has changed, and otherwise once a minute. Fluids will need
 * tanks next to the slots, a check in {@link #possibleRuns} and a delivery in {@link #deliver}.
 */
public final class BasicMachineBlockEntity extends MachineBlockEntity implements MenuProvider {
    /** After loading, a machine keeps its progress for this long, so that its energy source can start first. */
    private static final int START_UP_TICKS = 40;
    /** For this long after finishing something, the machine looks for the next recipe every tick. */
    private static final int ATTENTIVE_TICKS = 40;
    private static final int RECIPE_CHECK_INTERVAL = 1200;
    private static final int OUTPUT_CHECK_INTERVAL = 200;
    /** Both intervals count from here, because the original does. */
    private static final int CHECK_OFFSET = 5;
    /** A stuck output is only retried after this many attempts. */
    private static final int BLOCKED_OUTPUT_RETRY = 256;

    private static RecipeSelector recipeSelector = RecipeSelector.FIRST;

    private final BasicMachineBlock block;
    private final MachineProcess process;
    /** Results of the current job. They stay here until there is room for them. */
    private final List<ItemStack> pendingOutputs = new ArrayList<>();
    private long ticksSinceLoading;
    private int attentiveTicks;
    private int blockedOutputs;
    private boolean inventoryChanged = true;
    private boolean justFinished;

    public BasicMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GTMachines.BASIC_MACHINE_ENTITY.get(), pos, state,
                ((BasicMachineBlock) state.getBlock()).type().recipes().inputSlots(),
                ((BasicMachineBlock) state.getBlock()).type().recipes().outputSlots());
        this.block = (BasicMachineBlock) state.getBlock();
        this.process = new MachineProcess(block.processSettings());
    }

    /** Replaces how all basic machines choose between recipes. Meant for integrations, and only during startup. */
    public static void useRecipeSelector(RecipeSelector selector) {
        recipeSelector = selector;
    }

    /** For tests, which have to put it back. */
    static RecipeSelector recipeSelector() {
        return recipeSelector;
    }

    public MachineProcess process() {
        return process;
    }

    public MachineActivity activity() {
        return getBlockState().getValue(BasicMachineBlock.ACTIVITY);
    }

    /** Whether a job ended this tick. The screen then shows a full progress bar. */
    boolean justFinished() {
        return justFinished;
    }

    void tick() {
        if (ticksSinceLoading == 0 && activity() != MachineActivity.ACTIVE) moveItemsWithoutStarting(isRunning());
        ticksSinceLoading++;
        if (process.hasEnoughEnergy()) {
            show(work() ? MachineActivity.ACTIVE : MachineActivity.RUNNING);
        } else {
            if (ticksSinceLoading > START_UP_TICKS) {
                idle();
                show(MachineActivity.INACTIVE);
            }
            justFinished = false;
        }
        process.drainBuffer();
        if (attentiveTicks > 0) attentiveTicks--;
        inventoryChanged = false;
        setChanged();
    }

    /** One tick with energy. Returns whether there was a job. */
    private boolean work() {
        if (!process.hasJob() && !(shouldLookForRecipes() && startRecipe())) process.resetProgress();
        justFinished = false;
        boolean hadJob = process.hasJob();
        if (hadJob) {
            process.advance();
            if (process.isJobDone()) deliver();
        }
        process.endStroke();
        if (block.sides().autoOutput() != null) pushOutputs();
        return hadJob;
    }

    /** One tick without energy. */
    private void idle() {
        if (activity() == MachineActivity.ACTIVE) {
            playSound(SoundEvents.UI_BUTTON_CLICK.value());
            pushItems();
        }
        process.interrupt();
        if (shouldLookWhileIdle()) moveItemsWithoutStarting(true);
    }

    private boolean isRunning() {
        return activity() != MachineActivity.INACTIVE;
    }

    private boolean shouldLookForRecipes() {
        return attentiveTicks > 0 || inventoryChanged || !isRunning() || isTimeFor(RECIPE_CHECK_INTERVAL);
    }

    private boolean shouldLookWhileIdle() {
        return attentiveTicks > 0 || inventoryChanged || isRunning() || isTimeFor(RECIPE_CHECK_INTERVAL);
    }

    private boolean isTimeFor(int interval) {
        return ticksSinceLoading % interval == CHECK_OFFSET;
    }

    private void show(MachineActivity activity) {
        if (activity() == activity) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BasicMachineBlock.ACTIVITY, activity));
    }

    // Recipes

    /** Contents of the input slots, including empty ones. Must not be modified. */
    public List<ItemStack> inputs() {
        List<ItemStack> inputs = new ArrayList<>();
        for (int slot = 0; slot < inventory().inputSlots(); slot++) inputs.add(inventory().getStackInSlot(slot));
        return inputs;
    }

    private Optional<MachineRecipe> findRecipe() {
        List<ItemStack> inputs = inputs();
        if (inputs.stream().allMatch(ItemStack::isEmpty)) return Optional.empty();
        return recipeSelector.select(this, inputs);
    }

    public RecipeMap recipes() {
        return block.type().recipes();
    }

    /** Has to be called when the selector would now choose something else. The current job still ends as it began. */
    public void onRecipeSelectionChanged() {
        inventoryChanged = true;
    }

    /** Uses up the inputs of a recipe and starts working on it, if everything it needs is there. */
    private boolean startRecipe() {
        pullItems();
        Optional<MachineRecipe> found = findRecipe();
        if (found.isEmpty()) return false;
        MachineRecipe recipe = found.get();

        int runs = process.runsWithinPower(possibleRuns(recipe), recipe.energyPerTick());
        runs = new RecipeInputs(inventory(), recipe).consume(runs);
        if (runs == 0) return false;

        // Luck is decided now and not at the end, so waiting or reloading cannot change it.
        pendingOutputs.addAll(recipe.roll(level.random, runs));
        process.start(recipe.energyPerTick(), recipe.duration(), runs);
        wakeNeighbours(block.sides().inputs());
        return true;
    }

    /** Even without energy, a machine fetches inputs and makes room for the results. */
    private void moveItemsWithoutStarting(boolean pull) {
        if (pull) pullItems();
        findRecipe().ifPresent(this::possibleRuns);
    }

    /** How often the results of a recipe fit into the output slots, even if all of its random ones come out. */
    private int possibleRuns(MachineRecipe recipe) {
        // Without tanks, the fluids would be lost.
        if (!recipe.fluidOutputs().isEmpty()) return 0;
        pushItems();
        int runs = process.runsWithinBatchLimit(recipe.energyPerTick(), recipe.duration());
        for (int i = 0; i < recipe.outputs().size(); i++) {
            ItemStack output = recipe.outputs().get(i).item();
            ItemStack present = inventory().getStackInSlot(inventory().outputSlot(i));
            if (present.isEmpty()) {
                runs = Math.min(runs, Math.max(1, 64 / output.getCount()));
            } else {
                int room = ItemStack.isSameItemSameComponents(present, output) ? present.getMaxStackSize() - present.getCount() : 0;
                runs = Math.min(runs, room / output.getCount());
            }
            if (runs <= 0) {
                countBlockedOutput();
                return 0;
            }
        }
        return runs;
    }

    private void deliver() {
        for (int i = 0; i < pendingOutputs.size(); i++) {
            int slot = inventory().outputSlot(i % inventory().outputSlots());
            if (pendingOutputs.get(i).isEmpty() || !inventory().addWhole(slot, pendingOutputs.get(i))) continue;
            pendingOutputs.set(i, ItemStack.EMPTY);
            justFinished = true;
            attentiveTicks = ATTENTIVE_TICKS;
        }
        if (pendingOutputs.stream().allMatch(ItemStack::isEmpty)) {
            pendingOutputs.clear();
            process.finish();
            justFinished = true;
            attentiveTicks = ATTENTIVE_TICKS;
            wakeNeighbours(block.sides().outputs());
        } else {
            process.waitForRoom();
        }
    }

    // Items

    @Override
    protected void onInventoryChanged() {
        super.onInventoryChanged();
        inventoryChanged = true;
    }

    private void pullItems() {
        RelativeSide side = block.sides().autoInput();
        if (side == null) return;
        Direction direction = side.toDirection(facing());
        ItemMover.pull(level, worldPosition, direction, automationAccess(direction));
    }

    private void pushItems() {
        RelativeSide side = block.sides().autoOutput();
        if (side == null) return;
        Direction direction = side.toDirection(facing());
        ItemMover.push(level, worldPosition, direction, automationAccess(direction));
    }

    /** Empties the output slots, but takes breaks when nothing moves. */
    private void pushOutputs() {
        if (hasOutput() && (attentiveTicks > 0 || inventoryChanged || !isRunning() || blockedOutputs == 1
                || isTimeFor(OUTPUT_CHECK_INTERVAL))) {
            boolean changedBefore = inventoryChanged;
            inventoryChanged = false;
            pushItems();
            if (inventoryChanged) blockedOutputs = 0;
            else inventoryChanged = changedBefore;
        }
        if (hasOutput()) countBlockedOutput();
        else blockedOutputs = 0;
    }

    private void countBlockedOutput() {
        blockedOutputs = (blockedOutputs + 1) % BLOCKED_OUTPUT_RETRY;
    }

    private boolean hasOutput() {
        for (int i = 0; i < inventory().outputSlots(); i++) {
            if (!inventory().getStackInSlot(inventory().outputSlot(i)).isEmpty()) return true;
        }
        return false;
    }

    /** Tells machines next to the given sides that there may be new items or new room for them here. */
    private void wakeNeighbours(Set<RelativeSide> sides) {
        for (RelativeSide side : sides) {
            Direction direction = side.toDirection(facing());
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof BasicMachineBlockEntity neighbour) {
                neighbour.onNeighbourItemsChanged(direction.getOpposite());
            }
        }
    }

    private void onNeighbourItemsChanged(Direction direction) {
        RelativeSide side = RelativeSide.of(facing(), direction);
        if (block.sides().inputs().contains(side) || block.sides().outputs().contains(side)) inventoryChanged = true;
    }

    @Override
    public @Nullable IItemHandler automationAccess(@Nullable Direction direction) {
        RelativeSide side = direction == null ? null : RelativeSide.of(facing(), direction);
        boolean input = side == null || block.sides().inputs().contains(side);
        boolean output = side == null || block.sides().outputs().contains(side);
        if (!input && !output) return null;
        return new AutomationAccess(inventory(),
                (slot, stack) -> input && !inventory().isOutput(slot) && mayInsert(slot, stack),
                slot -> output && inventory().isOutput(slot));
    }

    /** Automation never spreads one kind of item over several slots, which would leave no room for other inputs. */
    private boolean mayInsert(int slot, ItemStack stack) {
        List<ItemStack> inputs = inputs();
        for (int i = 0; i < inputs.size(); i++) {
            if (ItemStack.isSameItemSameComponents(inputs.get(i), stack)) return i == slot;
        }
        return block.type().recipes().accepts(level, stack);
    }

    // Energy

    /** Takes in energy through the given side, or null if that side has no connection. */
    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction direction) {
        if (direction == null || !block.sides().energy().contains(RelativeSide.of(facing(), direction))) return null;
        return this::insertEnergy;
    }

    private long insertEnergy(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != block.processSettings().energyType()) return 0;
        if (process.isPacketTooBig(packetSize)) {
            if (!simulate) playSound(overchargeSound(type));
            return packets;
        }
        return process.insert(packetSize, packets, simulate);
    }

    /** With the original's default settings, too much energy is wasted with a noise but destroys nothing. */
    private static SoundEvent overchargeSound(EnergyType type) {
        return switch (type) {
            case HEAT, ELECTRICITY -> SoundEvents.GENERIC_EXPLODE.value();
            case ROTATION, PISTON -> SoundEvents.ITEM_BREAK;
        };
    }

    private void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS);
    }

    // Screen

    @Override
    public Component getDisplayName() {
        return Component.translatable(block.type().titleKey());
    }

    @Override
    public BasicMachineMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new BasicMachineMenu(id, playerInventory, this);
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        MachineProcess.State state = process.state();
        tag.putLong("energy", state.storedEnergy());
        tag.putLong("energy_per_tick", state.energyPerTick());
        tag.putLong("progress", state.progress());
        tag.putLong("required_energy", state.requiredEnergy());
        tag.putBoolean("pushed", state.pushed());
        tag.putBoolean("pushed_before", state.pushedBefore());
        ListTag outputs = new ListTag();
        for (ItemStack output : pendingOutputs) outputs.add(output.saveOptional(registries));
        tag.put("pending_outputs", outputs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.restore(new MachineProcess.State(
                tag.getLong("energy"), tag.getLong("energy_per_tick"), tag.getLong("progress"),
                tag.getLong("required_energy"), tag.getBoolean("pushed"), tag.getBoolean("pushed_before")));
        pendingOutputs.clear();
        for (Tag output : tag.getList("pending_outputs", Tag.TAG_COMPOUND)) {
            pendingOutputs.add(ItemStack.parseOptional(registries, (CompoundTag) output));
        }
    }
}
