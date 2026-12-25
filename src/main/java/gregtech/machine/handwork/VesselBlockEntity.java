package gregtech.machine.handwork;

import gregtech.machine.AutomationAccess;
import gregtech.machine.Climate;
import gregtech.machine.tank.TapFillable;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeOutput;
import gregtech.registry.GTHandwork;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** What is in a mixing bowl or a bathing pot: six things to work with, the results, and the same for fluids. */
public final class VesselBlockEntity extends HandworkBlockEntity implements TapFillable, Plungeable {
    static final int INPUTS = 6;
    private static final String TANKS_TAG = "tanks";
    private static final int TICKS_BETWEEN_RAIN = 600;
    private static final int RAIN_TICK = 10;
    /** It catches twice as much as a barrel. */
    private static final int SHARE_OF_RAIN = 2;
    /** The original looks at this many slots for something to show, so it can miss results of a pot. */
    private static final int VISIBLE_SLOTS = 7;

    private final VesselBlock block;
    private final HandRecipes recipes;
    private final HandTanks tanks;
    private Surface surface = Surface.NOTHING;

    public VesselBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.VESSEL_ENTITY.get(), pos, state, INPUTS + ((VesselBlock) state.getBlock()).kind().recipes().settings().outputSlots());
        block = (VesselBlock) state.getBlock();
        recipes = new HandRecipes(kind().recipes());
        tanks = new HandTanks(kind().recipes().settings().fluidInputSlots(), kind().recipes().settings().fluidOutputSlots(), block.capacity(),
                fluid -> kind().accepts(fluid, block.meltingPoint()), this);
    }

    VesselKind kind() {
        return block.kind();
    }

    public HandTanks tanks() {
        return tanks;
    }

    /** What clients know about it. */
    public Surface surface() {
        return surface;
    }

    public boolean isTable() {
        return block.isTable();
    }

    /** Mixes or bathes once. @return what it did, or empty if there is nothing to do or no space for the results */
    Optional<MachineRecipe> work() {
        MachineInputs inputs = new MachineInputs(IntStream.range(0, INPUTS).mapToObj(slots()::getStackInSlot).toList(), List.copyOf(tanks.inputs()));
        Optional<MachineRecipe> found = recipes.find(level, inputs).filter(this::hasSpaceFor);
        found.ifPresent(recipe -> {
            HandRecipes.useUp(recipe, slots(), INPUTS, tanks.inputs());
            List<ItemStack> results = recipe.roll(level.random, 1);
            for (int i = 0; i < results.size() && INPUTS + i < slots().getSlots(); i++) slots().insertItem(INPUTS + i, results.get(i), false);
            tanks.add(recipe.fluidOutputs());
        });
        return found;
    }

    private boolean hasSpaceFor(MachineRecipe recipe) {
        for (int i = 0; INPUTS + i < slots().getSlots(); i++) {
            ItemStack present = slots().getStackInSlot(INPUTS + i);
            if (present.isEmpty() || i >= recipe.outputs().size()) continue;
            RecipeOutput output = recipe.outputs().get(i);
            if (!ItemStack.isSameItemSameComponents(present, output.item())
                    || present.getCount() + output.item().getCount() > present.getMaxStackSize()) return false;
        }
        return tanks.haveSpaceFor(recipe.fluidOutputs(), fluid -> kind().endures(fluid, block.meltingPoint()));
    }

    void collectRain(Level level, BlockPos pos) {
        if (level.getGameTime() % TICKS_BETWEEN_RAIN != RAIN_TICK) return;
        BlockPos above = pos.above();
        BlockState cover = level.getBlockState(above);
        if (!cover.getFluidState().isEmpty() || cover.isFaceSturdy(level, above, Direction.DOWN) || cover.isFaceSturdy(level, above, Direction.UP)) return;
        int rain = SHARE_OF_RAIN * Climate.rainOnto(level, pos);
        if (rain > 0) tanks.fill(new FluidStack(Fluids.WATER, rain), FluidAction.EXECUTE);
    }

    @Override
    public int pourIn(FluidStack added) {
        return tanks.fill(added, FluidAction.EXECUTE);
    }

    @Override
    public long plunge() {
        return tanks.plunge();
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(slots(), this::mayInsert, slot -> slot >= INPUTS);
    }

    /** Everything goes to where there is some of it already, or to any slot if it is good for something. */
    private boolean mayInsert(int slot, ItemStack stack) {
        if (slot >= INPUTS) return false;
        for (int other = 0; other < INPUTS; other++) if (slots().getStackInSlot(other).is(stack.getItem())) return other == slot;
        return kind().recipes().accepts(level, stack);
    }

    private Surface currentSurface() {
        FluidStack fluid = tanks.visible();
        if (!fluid.isEmpty()) return Surface.of(fluid);
        for (int slot = VISIBLE_SLOTS - 1; slot >= 0; slot--) if (!slots().getStackInSlot(slot).isEmpty()) return Surface.of(slots().getStackInSlot(slot));
        return Surface.NOTHING;
    }

    @Override
    protected void writeLook(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(currentSurface().save(registries));
    }

    @Override
    protected void readLook(CompoundTag tag, HolderLookup.Provider registries) {
        surface = Surface.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TANKS_TAG, tanks.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tanks.load(HandTanks.listIn(tag, TANKS_TAG), registries);
    }
}
