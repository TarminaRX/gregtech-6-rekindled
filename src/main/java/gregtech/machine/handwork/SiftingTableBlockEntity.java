package gregtech.machine.handwork;

import gregtech.machine.AutomationAccess;
import gregtech.machine.rotation.LastClicks;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.SifterRecipes;
import gregtech.registry.GTHandwork;
import gregtech.tool.EffectStrength;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** One item on top of a sifting table, and twelve heaps of what fell through. */
public final class SiftingTableBlockEntity extends HandworkBlockEntity {
    static final int INPUT = 0;
    private static final int RESULTS = 12;
    private static final int TICKS_BETWEEN_SHAKES = 5;
    /** Without mining fatigue it takes twice as many shakes, which is two seconds. */
    private static final int HALF_OF_SHAKES = 4;
    private static final int MOST_SHAKES = 127;
    private static final float ENERGY_PER_EXHAUSTION = 1000;

    private static final String SHAKING_TAG = "shaking";
    private static final String SHAKES_TAG = "shakes";
    private static final String ABOVE_TAG = "above";
    private static final String BELOW_TAG = "below";

    private final HandRecipes recipes = new HandRecipes(SifterRecipes.SIFTER);
    /** Whether somebody has started. Who it is does not matter: everyone who clicked it last helps. */
    private boolean isShaking;
    private int shakes;
    private Surface above = Surface.NOTHING;
    private Surface below = Surface.NOTHING;

    public SiftingTableBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.SIFTING_TABLE_ENTITY.get(), pos, state, 1 + RESULTS);
    }

    /** What lies on top, as clients see it. */
    public Surface above() {
        return above;
    }

    public Surface below() {
        return below;
    }

    void useTop(Hand hand) {
        if (!slots().getStackInSlot(INPUT).isEmpty()) {
            isShaking = true;
            setChanged();
            return;
        }
        shakes = 0;
        ItemStack held = hand.held();
        if (held.isEmpty() || !SifterRecipes.SIFTER.accepts(level, held)) return;
        slots().setStackInSlot(INPUT, held.split(1));
    }

    void giveResults(Hand hand) {
        for (int slot = 1; slot <= RESULTS; slot++) {
            ItemStack stack = slots().getStackInSlot(slot);
            slots().setStackInSlot(slot, ItemStack.EMPTY);
            hand.give(stack, false, Vec3.atLowerCornerWithOffset(worldPosition, 0.5, 1, 0.5));
        }
    }

    void tick() {
        if (!isShaking || level.getGameTime() % TICKS_BETWEEN_SHAKES != 0) return;
        List<Player> workers = LastClicks.playersAt(level, worldPosition);
        isShaking = !workers.isEmpty();
        setChanged();
        if (isShaking && !slots().getStackInSlot(INPUT).isEmpty()) level.playSound(null, worldPosition, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 1, 1);
        workers.forEach(this::shake);
    }

    private void shake(Player player) {
        if (IntStream.rangeClosed(1, RESULTS).anyMatch(slot -> !slots().getStackInSlot(slot).isEmpty())) return;
        shakes = Math.min(MOST_SHAKES, shakes + EffectStrength.of(player, MobEffects.DIG_SPEED));
        if (shakes < HALF_OF_SHAKES * (EffectStrength.of(player, MobEffects.DIG_SLOWDOWN) + 1) && !player.hasInfiniteMaterials()) return;
        shakes = 0;
        ItemStack input = slots().getStackInSlot(INPUT);
        if (input.isEmpty()) return;
        Optional<MachineRecipe> found = recipes.find(level, new MachineInputs(List.of(input), List.of()));
        if (found.isEmpty()) {
            // Whatever this is, it falls through as a whole.
            slots().setStackInSlot(INPUT, ItemStack.EMPTY);
            slots().setStackInSlot(1, input);
            return;
        }
        MachineRecipe recipe = found.get();
        slots().extractItem(INPUT, recipe.inputs().getFirst().usedCount(), false);
        List<ItemStack> results = recipe.roll(level.random, 1);
        for (int i = 0; i < results.size() && i < RESULTS; i++) slots().setStackInSlot(1 + i, results.get(i));
        new Hand(player).exhaust(Math.abs(recipe.totalEnergy()) / ENERGY_PER_EXHAUSTION);
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(new SingleInput(slots(), INPUT), (slot, stack) -> slot == INPUT && SifterRecipes.SIFTER.accepts(level, stack), slot -> slot != INPUT);
    }

    @Override
    protected void writeLook(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(ABOVE_TAG, Surface.asGround(slots().getStackInSlot(INPUT)).save(registries));
        ItemStack first = IntStream.rangeClosed(1, RESULTS).mapToObj(slots()::getStackInSlot).filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
        tag.put(BELOW_TAG, Surface.asGround(first).save(registries));
    }

    @Override
    protected void readLook(CompoundTag tag, HolderLookup.Provider registries) {
        above = Surface.load(tag.getCompound(ABOVE_TAG), registries);
        below = Surface.load(tag.getCompound(BELOW_TAG), registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(SHAKING_TAG, isShaking);
        tag.putInt(SHAKES_TAG, shakes);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        isShaking = tag.getBoolean(SHAKING_TAG);
        shakes = tag.getInt(SHAKES_TAG);
    }
}
