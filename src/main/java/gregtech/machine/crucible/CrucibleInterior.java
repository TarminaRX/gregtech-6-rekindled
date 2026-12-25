package gregtech.machine.crucible;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.AutomationAccess;
import gregtech.machine.Climate;
import gregtech.machine.HeatDamage;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.melting.MaterialMix;
import gregtech.machine.multiblock.process.CrucibleSize;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Connects a {@link CrucibleProcess} to the world: what falls in, what heats it and what happens when it goes wrong. Small
 * and large crucibles both have one in their block entity.
 */
public final class CrucibleInterior implements EnergyReceiver {
    /**
     * What a crucible is like on the outside.
     *
     * @param mouth             where items are pulled in, from the corner of the block
     * @param rain              how much water one step of rain gives, see {@link Climate#rainOnto}
     * @param leastContactDamage from touching it while it is hot
     * @param mostContactDamage  from touching it
     */
    public record Shape(CrucibleSize size, AABB mouth, long rain, float leastContactDamage, float mostContactDamage) {
        /** Items inside, or lying just above the rim, are pulled in. */
        public static final Shape SMALL = new Shape(CrucibleSize.SMALL,
                new AABB(2 / 16.0, 2 / 16.0, 2 / 16.0, 14 / 16.0, 18 / 16.0, 14 / 16.0), MaterialUnits.UNIT / 1000, 1, 10);
        public static final Shape LARGE = new Shape(CrucibleSize.LARGE,
                new AABB(-0.5, 2 / 16.0, -0.5, 1.5, 3 + 2 / 16.0, 1.5), MaterialUnits.UNIT / 100, 0, Float.MAX_VALUE);
    }

    /** The block entity around it. */
    public interface Shell {
        /** Whether anything gets in or out. */
        boolean isComplete();

        /** The places that become lava if it melts. */
        Iterable<BlockPos> walls();
    }

    /** Steps of {@link #displayedLevel}. */
    public static final int LEVELS = 255;

    private static final int TICKS_BETWEEN_RAIN = 600;
    private static final int RAIN_TICK = 10;
    /** Vapour hurts above the first of these temperatures and sets fires above the second. */
    private static final long HURTING_VAPOUR = 320;
    private static final long BURNING_VAPOUR = 2000;
    private static final int FIRES_PER_UNIT = 9;
    private static final long KELVIN_PER_FIRE = 25;
    private static final float MOST_HAND_DAMAGE = 5;

    private final BlockEntity owner;
    private final Shell shell;
    private final Shape shape;
    private final CrucibleProcess process;
    /** Items that have not melted yet. One is added in every tick. */
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            owner.setChanged();
        }
    };
    private int displayedLevel;
    /** The molten material on top, or null if the surface is solid. */
    private @Nullable Material displayedMaterial;

    public <T extends BlockEntity & Shell> CrucibleInterior(T owner, Shape shape, Material material, boolean acidProof) {
        this.owner = owner;
        this.shell = owner;
        this.shape = shape;
        this.process = new CrucibleProcess(shape.size, material, acidProof);
    }

    public CrucibleProcess process() {
        return process;
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    /** How full it is, from 0 to {@link #LEVELS}. Known to clients. */
    public int displayedLevel() {
        return displayedLevel;
    }

    /** What the surface looks like. Known to clients. */
    public @Nullable Material displayedMaterial() {
        return displayedMaterial;
    }

    void onChanged() {
        owner.setChanged();
    }

    private Level level() {
        return owner.getLevel();
    }

    private BlockPos pos() {
        return owner.getBlockPos();
    }

    private long outside() {
        return Climate.temperature(level(), pos());
    }

    public void takeTemperatureOfSurroundings() {
        process.setTemperature(outside());
        onChanged();
    }

    // Every tick

    /** One tick of a complete crucible. It may be gone afterwards. */
    public void tick() {
        long outside = outside();
        process.beginTick();
        if (level().getGameTime() % TICKS_BETWEEN_RAIN == RAIN_TICK) collectRain(outside);
        if (inventory.getStackInSlot(0).isEmpty()) inventory.setStackInSlot(0, catchItem());
        meltItem(outside);
        process.finishTick(outside, new Dangers());
        if (owner.isRemoved()) return;
        onChanged();
        updateDisplay();
    }

    /** One tick of a crucible with a hole in it. */
    public void tickIncomplete(boolean isTimeToCool) {
        process.adapt(outside(), isTimeToCool);
        onChanged();
    }

    private void collectRain(long outside) {
        int rain = Climate.rainOnto(level(), pos());
        if (rain > 0) process.add(List.of(new MaterialAmount("Water", rain * shape.rain)), outside);
    }

    private ItemStack catchItem() {
        for (ItemEntity item : level().getEntitiesOfClass(ItemEntity.class, shape.mouth.move(pos()))) {
            if (!item.isAlive()) continue;
            item.discard();
            return item.getItem();
        }
        return ItemStack.EMPTY;
    }

    private void meltItem(long outside) {
        ItemStack stack = inventory.getStackInSlot(0);
        if (stack.isEmpty()) return;
        Optional<List<MaterialAmount>> contents = ItemContents.of(stack);
        if (contents.isEmpty()) {
            inventory.setStackInSlot(0, ItemStack.EMPTY);
            fizz(level(), pos());
        } else if (process.add(contents.get(), outside)) {
            inventory.extractItem(0, 1, false);
        }
    }

    private void updateDisplay() {
        Material top = process.contents().lightest();
        if (top != null && !process.isMolten(top)) top = null;
        int fillLevel = process.fillLevel(LEVELS);
        if (fillLevel == displayedLevel && top == displayedMaterial) return;
        displayedLevel = fillLevel;
        displayedMaterial = top;
        sendToClients();
    }

    public void sendToClients() {
        level().sendBlockUpdated(pos(), owner.getBlockState(), owner.getBlockState(), Block.UPDATE_CLIENTS);
    }

    // In and out

    /** @return false if there is no space, or a hole in the crucible */
    boolean add(List<MaterialAmount> added, long temperature) {
        if (!shell.isComplete() || !process.add(added, temperature)) return false;
        onChanged();
        return true;
    }

    /** Pours as much as a mold needs. Only metal that is completely molten can be poured. */
    public boolean pourInto(MetalTaker taker) {
        if (!shell.isComplete()) return false;
        MaterialMix contents = process.contents();
        for (Material material : contents.materials()) {
            boolean isFinal = material.resultOf(ProcessingStep.SMELTING).material().equals(material.name());
            if (!process.isMolten(material) || !isFinal) continue;
            long taken = taker.fill(material, contents.amountOf(material), process.temperature());
            if (taken > 0) {
                contents.remove(material, taken);
                onChanged();
                return true;
            }
        }
        return false;
    }

    /** Metal from another crucible above. If not all of it fits in, a single unit still might. */
    public long fill(Material material, long available, long temperature) {
        for (long amount : available > MaterialUnits.UNIT ? new long[] {available, MaterialUnits.UNIT} : new long[] {available}) {
            if (add(List.of(new MaterialAmount(material.name(), amount)), temperature)) return amount;
        }
        return 0;
    }

    /** Heat and cold add up. Strokes of an engine blow in air, but only while they push. */
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.HEAT && type != EnergyType.COLD && type != EnergyType.PISTON) return 0;
        if (simulate) return packets;
        long amount = packetSize * packets;
        switch (type) {
            case HEAT -> process.addHeat(Math.abs(amount));
            case COLD -> process.addHeat(-Math.abs(amount));
            default -> {
                if (amount > 0 && shell.isComplete()) process.blowAir(amount);
            }
        }
        onChanged();
        return packets;
    }

    /** Hoppers and pipes can throw items in, one stack at a time. */
    public IItemHandler automationAccess(Predicate<@Nullable Direction> takesFrom, @Nullable Direction side) {
        return new AutomationAccess(inventory,
                (slot, stack) -> takesFrom.test(side) && inventory.getStackInSlot(slot).isEmpty(), slot -> false);
    }

    /** What a click on the surface does: take out something solid, or use a bucket. Call it on the server only. */
    public void useHand(Player player, InteractionHand hand) {
        if (!new CrucibleScooping(this, player).byHand(hand)) new CrucibleFluids(this, player).useContainer(hand);
    }

    /** @return the effort, as for all tools */
    public long useShovel(Player player) {
        return new CrucibleScooping(this, player).withShovel();
    }

    void burnFingers(Player player) {
        HeatDamage.touch(player, process.temperature(), MOST_HAND_DAMAGE);
        onChanged();
    }

    /** Burns whoever touches it, and melts what is left of them. */
    public void touch(Entity entity) {
        if (process.temperature() <= HURTING_VAPOUR) {
            HeatDamage.touch(entity, process.temperature(), shape.mostContactDamage); // It may be freezing.
            return;
        }
        float damage = Math.clamp(HeatDamage.burn(process.temperature()), shape.leastContactDamage, shape.mostContactDamage);
        if (HeatDamage.apply(entity, damage) && !entity.isAlive()) {
            CreatureContents.of(entity).ifPresent(remains -> add(remains.materials(), remains.temperature().orElseGet(this::outside)));
        }
    }

    public void dropItem() {
        Containers.dropItemStack(level(), pos().getX(), pos().getY(), pos().getZ(), inventory.getStackInSlot(0));
    }

    // Dangers

    /** What happens when somebody breaks a hot crucible. */
    boolean spill() {
        return new Dangers().spill(process.temperature(), 1);
    }

    static void fizz(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
    }

    static boolean turnIntoLava(Level level, BlockPos pos) {
        return level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
    }

    private final class Dangers implements CrucibleProcess.Surroundings {
        private final Level level = level();
        private final BlockPos pos = pos();

        @Override
        public void fizz() {
            CrucibleInterior.fizz(level, pos);
        }

        @Override
        public void boilAway(Material material, long amount) {
            fizz();
            if (material.boilingPoint() >= HURTING_VAPOUR) {
                burnEveryone(shape.size.heatDamageFactor() * HeatDamage.burn(material.boilingPoint()));
            }
            if (material.boilingPoint() >= BURNING_VAPOUR) lightFires(Math.max(1, FIRES_PER_UNIT * amount / MaterialUnits.UNIT));
        }

        @Override
        public void explode(long strength) {
            level.removeBlock(pos, false);
            level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, strength, Level.ExplosionInteraction.BLOCK);
        }

        @Override
        public void dissolve() {
            fizz();
            level.removeBlock(pos, false);
        }

        @Override
        public void meltDown(long temperature) {
            spill(temperature, shape.size.heatDamageFactor());
        }

        boolean spill(long temperature, float damageFactor) {
            fizz();
            if (temperature >= HURTING_VAPOUR) burnEveryone(damageFactor * HeatDamage.burn(temperature));
            lightFires(temperature / KELVIN_PER_FIRE);
            boolean spilled = false;
            for (BlockPos wall : shell.walls()) spilled |= turnIntoLava(level, wall);
            return spilled;
        }

        private void lightFires(long fires) {
            SplashedFire.light(level, pos, shape.size.dangerRange(), fires);
        }

        private void burnEveryone(float damage) {
            int range = shape.size.dangerRange();
            AABB area = new AABB(pos).inflate(range, 0, range).expandTowards(0, range, 0).expandTowards(0, -1, 0);
            level.getEntitiesOfClass(LivingEntity.class, area).forEach(living -> HeatDamage.apply(living, damage));
        }
    }

    // Saving

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.put("contents", SavedMaterials.save(process.contents().amounts()));
        tag.putLong("energy", process.energy());
        tag.putLong("temperature", process.temperature());
        tag.putLong("previous_temperature", process.previousTemperature());
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        process.contents().clear();
        process.contents().addAll(SavedMaterials.load(tag.getList("contents", Tag.TAG_COMPOUND)));
        if (tag.contains("temperature")) {
            process.load(tag.getLong("energy"), tag.getLong("temperature"), tag.getLong("previous_temperature"));
        }
    }

    /** Clients only learn what they can see. */
    public CompoundTag saveForClients() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("level", displayedLevel);
        tag.putString("surface", SavedMaterials.nameOf(displayedMaterial));
        return tag;
    }

    public void loadOnClient(CompoundTag tag) {
        displayedLevel = tag.getInt("level");
        displayedMaterial = SavedMaterials.find(tag.getString("surface"));
    }
}
