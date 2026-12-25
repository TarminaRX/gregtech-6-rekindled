package gregtech.machine.handwork;

import gregtech.recipe.JuicerRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTHandwork;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** The juice in a juicer. Only pipes, taps and containers in the hand get it out. */
public final class JuicerBlockEntity extends HandworkBlockEntity implements Plungeable {
    private static final String TANKS_TAG = "tanks";
    private static final int CAPACITY = 1_000_000;
    private static final int SAFE_DISTANCE = 100;
    private static final float ENERGY_PER_EXHAUSTION = 10_000;

    private final HandRecipes recipes = new HandRecipes(JuicerRecipes.JUICER);
    private final HandTanks tanks = new HandTanks(0, JuicerRecipes.JUICER.settings().fluidOutputSlots(), CAPACITY, fluid -> false, this);
    private final long meltingPoint;
    private Surface surface = Surface.NOTHING;

    public JuicerBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.JUICER_ENTITY.get(), pos, state, 0);
        meltingPoint = ((JuicerBlock) state.getBlock()).meltingPoint();
    }

    public HandTanks tanks() {
        return tanks;
    }

    public Surface surface() {
        return surface;
    }

    /** Squeezes one of the held items, or else fills the held container. */
    void use(Hand hand) {
        Optional<MachineRecipe> found = recipes.find(level, new MachineInputs(List.of(hand.held()), List.of()))
                .filter(recipe -> tanks.haveSpaceFor(recipe.fluidOutputs(), this::endures));
        if (found.isEmpty()) {
            tanks.fillHeld(hand);
            return;
        }
        MachineRecipe recipe = found.get();
        hand.held().shrink(recipe.inputs().getFirst().usedCount()); // Even in creative mode, as in the original.
        recipe.roll(level.random, 1).forEach(rest -> hand.give(rest, true));
        tanks.add(recipe.fluidOutputs());
        hand.exhaust(Math.abs(recipe.totalEnergy()) / ENERGY_PER_EXHAUSTION);
        level.playSound(null, worldPosition, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 1, 1);
    }

    private boolean endures(FluidStack fluid) {
        return HandTanks.temperatureOf(fluid) < meltingPoint - SAFE_DISTANCE && !HandTanks.isLighterThanAir(fluid);
    }

    @Override
    public long plunge() {
        return tanks.plunge();
    }

    @Override
    public @Nullable IItemHandler automationAccess(@Nullable Direction side) {
        return null;
    }

    @Override
    protected void writeLook(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(Surface.of(tanks.visible()).save(registries));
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
