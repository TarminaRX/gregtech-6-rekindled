package gregtech.machine.basic;

import gregtech.cover.CoverAccess;
import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.CustomNames;
import gregtech.machine.AutomationAccess;
import gregtech.machine.ItemMover;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.RelativeSide;
import gregtech.machine.SwitchableSource;
import gregtech.machine.computer.UsbCables;
import gregtech.machine.extender.Neighbour;
import gregtech.machine.processing.MachineProcess;
import gregtech.machine.tank.FittingAccess;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeMemory;
import gregtech.recipe.UnboxinatorRecipes;
import gregtech.registry.GTMachines;
import java.util.stream.Stream;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.Set;

/**
 * Runs a basic machine: looks for recipes, puts energy into them and delivers the results.
 *
 * <p>To save time it only looks for recipes when something has changed, and otherwise once a minute.
 *
 * <p>Large machines work the same way. They only override whether they are complete and where things leave them.
 */
public class BasicMachineBlockEntity extends MachineBlockEntity implements MenuProvider, ItemNeighbour, Switchable, MachineStatus, FittingAccess {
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
    private static final int TICKS_PER_SECOND = 20;

    private static RecipeSelector recipeSelector = RecipeSelector.FIRST;

    private final BasicMachineBlock block;
    private final MachineProcess process;
    private final MachineTanks tanks;
    private final RecipeMemory memory = new RecipeMemory();
    private final MachineModes modes = new MachineModes();
    /** Results of the current job. They stay here until there is room for them. */
    private final List<ItemStack> pendingOutputs = new ArrayList<>();
    private final List<FluidStack> pendingFluids = new ArrayList<>();
    private long ticksSinceLoading;
    private final MachineHazards hazards = new MachineHazards();
    private int attentiveTicks;
    private int blockedOutputs;
    private boolean inventoryChanged = true;
    private boolean justFinished;
    /** Covers switch it off and on. */
    private boolean switchedOff;
    /** Whether something next to it has changed since the last tick. */
    private boolean neighbourChanged;
    private boolean hasLookedAround;
    /** Whether it had everything for a job when it last looked. */
    private boolean couldStart;

    public BasicMachineBlockEntity(BlockPos pos, BlockState state) {
        this(GTMachines.BASIC_MACHINE_ENTITY.get(), pos, state);
    }

    protected BasicMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state,
                ((BasicMachineBlock) state.getBlock()).type().recipes().settings().inputSlots(),
                ((BasicMachineBlock) state.getBlock()).type().recipes().settings().outputSlots(),
                ((BasicMachineBlock) state.getBlock()).type().recipes().needsPlan());
        this.block = (BasicMachineBlock) state.getBlock();
        this.process = new MachineProcess(block.processSettings());
        this.tanks = new MachineTanks(block.type().recipes().settings(), block.definition().parameters().getInt("gt.tankcap"),
                block.processSettings().parallelRuns(), this::onInventoryChanged);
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

    public MachineTanks tanks() {
        return tanks;
    }

    public MachineActivity activity() {
        return getBlockState().getValue(BasicMachineBlock.ACTIVITY);
    }

    /** Whether a job ended this tick. The screen then shows a full progress bar. */
    boolean justFinished() {
        return justFinished;
    }

    /** Whether it may work. Large machines have to be complete. */
    protected boolean isReady() {
        return true;
    }

    /** The same, but looks more closely instead of relying on what it knows. */
    protected boolean checkReady() {
        return true;
    }

    /** Called when it looks different, because it starts, stops, or has something to do. */
    protected void onActivityChanged() {}

    /** Called when it has used up the inputs of a recipe. */
    protected void onJobStarted() {}

    protected void tick() {
        lookAround();
        ticksSinceLoading++;
        if (neighbourChanged) switchSources();
        neighbourChanged = false;
        if (!switchedOff) process.passTime();
        pushFluids();
        if (process.hasEnoughEnergy() && isReady()) {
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
        if (isRunning()) hazards.check(this, ticksSinceLoading, List.of(block.processSettings().energyType()), MachineHazards.Proofing.NONE);
    }

    /**
     * The first thing it does. Covers go before their machine, and one that asks before this would switch off a machine
     * that has work waiting, together with the flame below it.
     */
    private void lookAround() {
        if (hasLookedAround) return;
        hasLookedAround = true;
        if (checkReady() && activity() != MachineActivity.ACTIVE) moveItemsWithoutStarting(isRunning());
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
        if (block.sides().autoOutput() != null && modes.pushesItems()) pushOutputs();
        return hadJob;
    }

    /** One tick without energy. */
    private void idle() {
        if (activity() == MachineActivity.ACTIVE) {
            playSound(interruptSound());
            pushItems();
        }
        process.interrupt();
        if (!shouldLookWhileIdle()) return;
        if (!isReady()) checkReady();
        moveItemsWithoutStarting(true);
    }

    private SoundEvent interruptSound() {
        if (block.needsIgnition()) return SoundEvents.FIRE_EXTINGUISH;
        return block.processSettings().keepsProgressWhenIdle() ? SoundEvents.ITEM_BREAK : SoundEvents.UI_BUTTON_CLICK.value();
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
        onActivityChanged();
    }

    // Recipes

    /** Contents of the input slots and tanks, including empty ones. */
    public MachineInputs inputs() {
        return inputsWith(tanks.inputContents());
    }

    private MachineInputs inputsWith(List<FluidStack> fluids) {
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < inventory().inputSlots(); slot++) items.add(contentOf(slot));
        if (inventory().hasPlanSlot()) items.add(contentOf(inventory().planSlot()));
        return new MachineInputs(items, fluids);
    }

    /** What lies in a slot. A USB cable has the data of a block next to the machine on it. */
    private ItemStack contentOf(int slot) {
        return UsbCables.read(level, worldPosition, recipes(), inventory().getStackInSlot(slot), inventory().hasPlanSlot() && slot == inventory().planSlot());
    }

    /** A recipe, and whether its fluids are in the output tanks. */
    private record Found(MachineRecipe recipe, boolean fromOutputs) {}

    private Optional<Found> findRecipe() {
        Optional<Found> found = findRecipe(inputs()).map(recipe -> new Found(recipe, false));
        if (found.isPresent() || !block.reusesOutputs()) return found;
        return findRecipe(inputsWith(tanks.outputContents())).map(recipe -> new Found(recipe, true));
    }

    private Optional<MachineRecipe> findRecipe(MachineInputs inputs) {
        if (inputs.isEmpty()) return Optional.empty();
        // Whatever needs more than the machine can take in would never get done.
        return recipeSelector.select(this, inputs)
                .filter(recipe -> recipe.energyPerTick() <= block.processSettings().limits().maximum());
    }

    /** The recipe that runs with these inputs if nobody chooses another one. */
    public Optional<MachineRecipe> usualRecipe(MachineInputs inputs) {
        return recipes().find(level, inputs, memory);
    }

    /** The recipe that the machine found last. */
    public RecipeMemory memory() {
        return memory;
    }

    public RecipeMap recipes() {
        return block.type().recipes();
    }

    /** Has to be called when the selector would now choose something else. The current job still ends as it began. */
    public void onRecipeSelectionChanged() {
        inventoryChanged = true;
    }

    // Tools

    /** A screwdriver switches what the machine waits for. */
    long cycleModes(UseOnContext context) {
        long effort = modes.cycle(context);
        onInventoryChanged();
        return effort;
    }

    /** A monkey wrench switches what the machine does by itself on a side. */
    long toggleAutomation(UseOnContext context) {
        long effort = modes.toggle(context, block.sides(), facing());
        if (effort > 0) onInventoryChanged();
        return effort;
    }

    /** What a magnifying glass reads. */
    void tellModes(UseOnContext context) {
        modes.tell(context, block.sides());
    }

    /** A soft hammer throws away the current job, whose inputs are already used up. */
    void reset() {
        process.abandon();
        pendingOutputs.clear();
        pendingFluids.clear();
        onInventoryChanged();
    }

    /** A machine with a flame starts if it is lit, or has been running just before. */
    void ignite() {
        attentiveTicks = ATTENTIVE_TICKS;
    }

    /** Uses up the inputs of a recipe and starts working on it, if everything it needs is there. */
    private boolean startRecipe() {
        couldStart = false;
        pullItems();
        pullFluids();
        Optional<Found> found = findRecipe();
        if (found.isEmpty()) return false;
        MachineRecipe recipe = found.get().recipe;

        int runs = process.runsWithinPower(possibleRuns(recipe), recipe.energyPerTick());
        couldStart = runs > 0;
        if (switchedOff) return false;
        if (block.needsIgnition() && attentiveTicks == 0 && activity() != MachineActivity.ACTIVE) return false;
        runs = new RecipeInputs(inventory(), this::contentOf, tanks, recipe, found.get().fromOutputs).consume(runs);
        if (runs == 0) return false;

        // Luck is decided now and not at the end, so waiting or reloading cannot change it.
        pendingOutputs.addAll(recipe.roll(level.random, runs));
        for (FluidStack fluid : recipe.fluidOutputs()) pendingFluids.add(fluid.copyWithAmount(fluid.getAmount() * runs));
        process.start(recipe.energyPerTick(), recipe.duration(), runs);
        wakeNeighbours(block.sides().inputs(), false);
        onJobStarted();
        return true;
    }

    /** Even without energy, a machine fetches inputs and makes room for the results. */
    private void moveItemsWithoutStarting(boolean pull) {
        if (pull) {
            pullItems();
            pullFluids();
        }
        couldStart = findRecipe().filter(found -> possibleRuns(found.recipe) > 0).isPresent();
    }

    private boolean areOutputsEmpty() {
        return IntStream.range(0, inventory().outputSlots()).allMatch(output -> inventory().getStackInSlot(inventory().outputSlot(output)).isEmpty());
    }

    /** How often the results of a recipe fit into the output slots and tanks, even if all of its random ones come out. */
    private int possibleRuns(MachineRecipe recipe) {
        pushItems();
        if (recipes() == UnboxinatorRecipes.UNBOXINATOR && UnboxinatorRecipes.isLuck(recipe)) return areOutputsEmpty() ? 1 : 0;
        int runs = process.runsWithinBatchLimit(recipe.energyPerTick(), recipe.duration());
        for (int i = 0; i < recipe.outputs().size(); i++) {
            ItemStack output = recipe.outputs().get(i).item();
            ItemStack present = inventory().getStackInSlot(inventory().outputSlot(i));
            if (present.isEmpty()) {
                runs = Math.min(runs, Math.max(1, 64 / output.getCount()));
            } else if (modes.waitsForEmptyOutput()) {
                runs = 0;
            } else {
                int room = ItemStack.isSameItemSameComponents(present, output) ? present.getMaxStackSize() - present.getCount() : 0;
                runs = Math.min(runs, room / output.getCount());
            }
            if (runs <= 0) {
                countBlockedOutput();
                return 0;
            }
        }
        if (!tanks.hasRoomFor(recipe.fluidOutputs(), block.processSettings().parallelRuns())) return 0;
        if (modes.waitsForEmptyOutput() && !recipe.fluidOutputs().isEmpty() && tanks.outputs().stream().anyMatch(tank -> !tank.isEmpty())) return 0;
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
        if (pendingFluids.removeIf(tanks::deliver)) {
            justFinished = true;
            attentiveTicks = ATTENTIVE_TICKS;
        }
        if (pendingFluids.isEmpty() && pendingOutputs.stream().allMatch(ItemStack::isEmpty)) {
            pendingOutputs.clear();
            process.finish();
            justFinished = true;
            attentiveTicks = ATTENTIVE_TICKS;
            wakeNeighbours(block.sides().outputs(), true);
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

    /** What is next to one of its own sides. */
    protected final Outlet neighbour(RelativeSide side) {
        return new Outlet(worldPosition, side.toDirection(facing()));
    }

    /** Where it fetches items or fluids by itself, or null if it does not reach anything. */
    protected @Nullable Outlet inlet(RelativeSide side) {
        return neighbour(side);
    }

    /** Where it puts items by itself, or null if there is no such place. */
    protected @Nullable Outlet itemOutlet(RelativeSide side) {
        return neighbour(side);
    }

    /** Where it puts a fluid by itself, or null if there is no such place. */
    protected @Nullable Outlet fluidOutlet(RelativeSide side, FluidStack fluid) {
        return neighbour(side);
    }

    private void pullItems() {
        RelativeSide side = modes.pullsItems() ? block.sides().autoInput() : null;
        Outlet inlet = side == null ? null : inlet(side);
        if (inlet != null) ItemMover.pull(level, inlet.from(), inlet.direction(), ownSlots(side));
    }

    private void pushItems() {
        RelativeSide side = modes.pushesItems() ? block.sides().autoOutput() : null;
        Outlet outlet = side == null ? null : itemOutlet(side);
        if (outlet != null) ItemMover.push(level, outlet.from(), outlet.direction(), ownSlots(side));
    }

    /** Its slots as they are from a side, behind the cover there. */
    private @Nullable IItemHandler ownSlots(RelativeSide side) {
        Direction direction = side.toDirection(facing());
        return CoverAccess.items(this, direction, automationAccess(direction));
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
    private void wakeNeighbours(Set<RelativeSide> sides, boolean outputs) {
        for (RelativeSide side : sides) {
            Outlet outlet = outputs ? itemOutlet(side) : inlet(side);
            if (outlet != null && level.getBlockEntity(outlet.target()) instanceof ItemNeighbour neighbour) {
                neighbour.onNeighbourItemsChanged(outlet.targetSide());
            }
        }
    }

    @Override
    public final void onNeighbourItemsChanged(Direction direction) {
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
                (slot, stack) -> input && inventory().isInput(slot) && mayInsert(slot, stack),
                slot -> output && inventory().isOutput(slot));
    }

    /** Automation never spreads one kind of item over several slots, which would leave no room for other inputs. */
    private boolean mayInsert(int slot, ItemStack stack) {
        if (modes.fillsEmptyInputsOnly() && !inventory().getStackInSlot(slot).isEmpty()) return false;
        for (int i = 0; i < inventory().inputSlots(); i++) {
            if (ItemStack.isSameItemSameComponents(inventory().getStackInSlot(i), stack)) return i == slot;
        }
        return block.type().recipes().accepts(level, stack, inputs());
    }

    // Fluids

    /** What pipes can do on a side, or null if they cannot do anything there. */
    public @Nullable IFluidHandler fluidAccess(@Nullable Direction direction) {
        SideSettings.Fluids sides = block.sides().fluids();
        RelativeSide side = direction == null ? null : RelativeSide.of(facing(), direction);
        // Nothing goes in where the machine pushes something out.
        boolean input = !tanks.inputs().isEmpty() && (side == null || sides.inputs().contains(side) && (side != sides.autoOutput() || !modes.pushesFluids()));
        boolean output = !tanks.outputs().isEmpty() && (side == null || sides.outputs().contains(side));
        if (!input && !output) return null;
        return new MachineFluidAccess(tanks, input, output, this::isUseful, level.getGameTime() / TICKS_PER_SECOND);
    }

    @Override
    public @Nullable IFluidHandler fittingFluids(Direction side) {
        return new MachineFittingAccess(tanks, this::isUseful);
    }

    private boolean isUseful(FluidStack fluid) {
        return block.type().recipes().accepts(level, fluid);
    }

    /** The tank at an outlet, or null. */
    protected final @Nullable IFluidHandler tankAt(@Nullable Outlet outlet) {
        return outlet == null ? null : level.getCapability(Capabilities.FluidHandler.BLOCK, outlet.target(), outlet.targetSide());
    }

    private void pullFluids() {
        RelativeSide side = block.sides().fluids().autoInput();
        if (tanks.inputs().isEmpty() || side == null || !modes.pullsFluids()) return;
        IFluidHandler source = tankAt(inlet(side));
        if (source == null) return;
        for (int i = 0; i < source.getTanks(); i++) {
            FluidStack offered = source.getFluidInTank(i);
            if (!offered.isEmpty() && CoverAccess.blocksFluidIn(this, side.toDirection(facing()), offered)) continue;
            int wanted = offered.isEmpty() ? 0 : tanks.fill(offered, this::isUseful, FluidAction.SIMULATE);
            if (wanted > 0) tanks.fill(source.drain(offered.copyWithAmount(wanted), FluidAction.EXECUTE), this::isUseful, FluidAction.EXECUTE);
        }
    }

    /** Happens every tick, whether the machine is running or not. */
    private void pushFluids() {
        RelativeSide side = block.sides().fluids().autoOutput();
        if (side == null || !modes.pushesFluids()) return;
        for (FluidTank tank : tanks.outputs()) {
            IFluidHandler target = tank.isEmpty() ? null : tankAt(fluidOutlet(side, tank.getFluid()));
            if (target != null) tank.drain(target.fill(tank.getFluid().copy(), FluidAction.EXECUTE), FluidAction.EXECUTE);
        }
    }

    // Energy

    /** Takes in energy through the given side, or null if that side has no connection. */
    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction direction) {
        if (block.processSettings().energyType() == EnergyType.TIME) return null;
        if (direction == null || !block.sides().energy().contains(RelativeSide.of(facing(), direction))) return null;
        return this::insertEnergy;
    }

    private long insertEnergy(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (switchedOff) return 0;
        if (type != block.processSettings().energyType()) return 0;
        if (process.isPacketTooBig(packetSize)) {
            if (!simulate) {
                playSound(OverchargeSounds.of(type));
                MachineHazards.overcharge(level, worldPosition, packetSize, type);
            }
            return packets;
        }
        return process.insert(packetSize, packets, simulate);
    }

    protected final void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS);
    }

    // Covers

    @Override
    public final boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** While it is off it takes no energy, so that it stops, but its slots and tanks can still be used. */
    @Override
    public final void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        switchedOff = !on;
        switchSources();
        setChanged();
    }

    final void onNeighbourChanged() {
        neighbourChanged = true;
    }

    /** Whatever gives it energy goes on and off with it, see {@link SwitchableSource}. */
    private void switchSources() {
        sources().forEach(source -> SwitchableSource.tell(source, block.processSettings().energyType(), !switchedOff));
    }

    /** The blocks that it switches together with itself, if they give the energy that it needs. */
    protected Stream<Neighbour> sources() {
        return Stream.of(Direction.values()).filter(side -> block.sides().energy().contains(RelativeSide.of(facing(), side)))
                .map(side -> Neighbour.next(level, worldPosition, side));
    }

    @Override
    public final boolean couldWork() {
        if (level != null && !level.isClientSide) lookAround();
        return couldStart || isWorking() || process.hasJob() || attentiveTicks > 0 && blockedOutputs != 0;
    }

    @Override
    public final boolean isWorking() {
        return activity() == MachineActivity.ACTIVE;
    }

    @Override
    public final boolean hasSucceeded() {
        return justFinished;
    }

    // Screen

    @Override
    public Component getDisplayName() {
        return CustomNames.of(this, Component.translatable(block.type().titleKey()));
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
        if (switchedOff) tag.putBoolean("switched_off", true);
        tag.putLong("energy_per_tick", state.energyPerTick());
        tag.putLong("progress", state.progress());
        tag.putLong("required_energy", state.requiredEnergy());
        tag.putBoolean("pushed", state.pushed());
        tag.putBoolean("pushed_before", state.pushedBefore());
        ListTag outputs = new ListTag();
        for (ItemStack output : pendingOutputs) outputs.add(output.saveOptional(registries));
        tag.put("pending_outputs", outputs);
        ListTag fluids = new ListTag();
        for (FluidStack fluid : pendingFluids) fluids.add(fluid.saveOptional(registries));
        tag.put("pending_fluids", fluids);
        tanks.save(tag, registries);
        modes.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        switchedOff = tag.getBoolean("switched_off");
        process.restore(new MachineProcess.State(
                tag.getLong("energy"), tag.getLong("energy_per_tick"), tag.getLong("progress"),
                tag.getLong("required_energy"), tag.getBoolean("pushed"), tag.getBoolean("pushed_before")));
        pendingOutputs.clear();
        for (Tag output : tag.getList("pending_outputs", Tag.TAG_COMPOUND)) {
            pendingOutputs.add(ItemStack.parseOptional(registries, (CompoundTag) output));
        }
        pendingFluids.clear();
        for (Tag fluid : tag.getList("pending_fluids", Tag.TAG_COMPOUND)) {
            pendingFluids.add(FluidStack.parseOptional(registries, (CompoundTag) fluid));
        }
        tanks.load(tag, registries);
        modes.load(tag);
    }
}
