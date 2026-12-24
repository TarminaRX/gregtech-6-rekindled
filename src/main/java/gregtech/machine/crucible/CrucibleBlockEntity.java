package gregtech.machine.crucible;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.AutomationAccess;
import gregtech.machine.Climate;
import gregtech.machine.FireSpreader;
import gregtech.machine.HeatDamage;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.melting.MaterialMix;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import gregtech.registry.GTCrucibles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Connects a {@link CrucibleProcess} to the world: what falls in, what heats it and what happens when it goes wrong. */
public final class CrucibleBlockEntity extends BlockEntity implements EnergyReceiver {
    /** Steps of {@link #displayedLevel}. */
    public static final int LEVELS = 255;

    private static final long TOO_HOT_TO_MOVE = 1300;
    private static final int TICKS_BETWEEN_RAIN = 600;
    private static final int RAIN_TICK = 10;
    private static final double DANGER_RANGE = 3;
    /** Vapour hurts above the first of these temperatures and sets fires above the second. */
    private static final long HURTING_VAPOUR = 320;
    private static final long BURNING_VAPOUR = 2000;
    private static final int FIRES_PER_UNIT = 9;
    private static final long KELVIN_PER_FIRE = 25;
    /** Items inside, or lying just above the rim, are pulled in. */
    private static final AABB MOUTH = new AABB(2 / 16.0, 2 / 16.0, 2 / 16.0, 14 / 16.0, 18 / 16.0, 14 / 16.0);
    private static final float MOST_CONTACT_DAMAGE = 10;
    private static final float MOST_HAND_DAMAGE = 5;

    private final CrucibleProcess process;
    /** Items that have not melted yet. One is added in every tick. */
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private int displayedLevel;
    /** The molten material on top, or null if the surface is solid. */
    private @Nullable Material displayedMaterial;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(GTCrucibles.CRUCIBLE_ENTITY.get(), pos, state);
        CrucibleBlock block = (CrucibleBlock) state.getBlock();
        process = new CrucibleProcess(block.material(), block.isAcidProof());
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

    void takeTemperatureOfSurroundings() {
        process.setTemperature(Climate.temperature(level, worldPosition));
        setChanged();
    }

    void tick(Level level, BlockPos pos) {
        long outside = Climate.temperature(level, pos);
        process.beginTick();
        if (level.getGameTime() % TICKS_BETWEEN_RAIN == RAIN_TICK) collectRain(outside);
        if (inventory.getStackInSlot(0).isEmpty()) inventory.setStackInSlot(0, catchItem(level, pos));
        meltItem(outside);
        process.finishTick(outside, new Dangers(level, pos));
        if (isRemoved()) return;
        setChanged();
        updateDisplay(level, pos);
    }

    private void collectRain(long outside) {
        int rain = Climate.rainOnto(level, worldPosition);
        if (rain > 0) process.add(List.of(new MaterialAmount("Water", rain * (MaterialUnits.UNIT / 1000))), outside);
    }

    private static ItemStack catchItem(Level level, BlockPos pos) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, MOUTH.move(pos))) {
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
            fizz(level, worldPosition);
        } else if (process.add(contents.get(), outside)) {
            inventory.extractItem(0, 1, false);
        }
    }

    private void updateDisplay(Level level, BlockPos pos) {
        Material top = process.contents().lightest();
        if (top != null && !process.isMolten(top)) top = null;
        int fillLevel = process.fillLevel(LEVELS);
        if (fillLevel != displayedLevel || top != displayedMaterial) {
            displayedLevel = fillLevel;
            displayedMaterial = top;
            level.sendBlockUpdated(pos, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (getBlockState().getValue(CrucibleBlock.OVERHEATING) != process.isOverheating()) {
            level.setBlock(pos, getBlockState().setValue(CrucibleBlock.OVERHEATING, process.isOverheating()), Block.UPDATE_CLIENTS);
        }
    }

    /** Pours as much as a mold needs. Only metal that is completely molten can be poured. */
    boolean pourInto(MetalTaker taker) {
        MaterialMix contents = process.contents();
        for (Material material : contents.materials()) {
            boolean isFinal = material.resultOf(ProcessingStep.SMELTING).material().equals(material.name());
            if (!process.isMolten(material) || !isFinal) continue;
            long taken = taker.fill(material, contents.amountOf(material), process.temperature());
            if (taken > 0) {
                contents.remove(material, taken);
                setChanged();
                return true;
            }
        }
        return false;
    }

    /** Metal from another crucible above. If not all of it fits in, a single unit still might. */
    long fill(Material material, long available, long temperature) {
        for (long amount : available > MaterialUnits.UNIT ? new long[] {available, MaterialUnits.UNIT} : new long[] {available}) {
            if (process.add(List.of(new MaterialAmount(material.name(), amount)), temperature)) {
                setChanged();
                return amount;
            }
        }
        return 0;
    }

    /** Heat adds up. Strokes of an engine blow in air, but only while they push. */
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.HEAT && type != EnergyType.PISTON) return 0;
        if (simulate) return packets;
        if (type == EnergyType.HEAT) process.addHeat(Math.abs(packetSize * packets));
        else if (packetSize * packets > 0) process.blowAir(packetSize * packets);
        setChanged();
        return packets;
    }

    void burnFingers(Player player) {
        HeatDamage.touch(player, process.temperature(), MOST_HAND_DAMAGE);
        setChanged();
    }

    void touch(Entity entity) {
        if (!HeatDamage.touch(entity, process.temperature(), MOST_CONTACT_DAMAGE) || process.temperature() <= HURTING_VAPOUR) return;
        if (entity instanceof LivingEntity && !entity.isAlive()) {
            CreatureContents.of(entity).ifPresent(remains -> process.add(remains.materials(),
                    remains.temperature().orElseGet(() -> Climate.temperature(level, worldPosition))));
        }
    }

    boolean isTooHotToMove() {
        return process.temperature() >= TOO_HOT_TO_MOVE;
    }

    /** What happens when somebody breaks a hot crucible. */
    boolean spill(Level level, BlockPos pos) {
        return new Dangers(level, pos).spill(process.temperature(), 1);
    }

    void dropItem() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), inventory.getStackInSlot(0));
    }

    /** Hoppers and pipes can throw items in from above. */
    public @Nullable IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(inventory,
                (slot, stack) -> side == Direction.UP && inventory.getStackInSlot(slot).isEmpty(), slot -> false);
    }

    static void fizz(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
    }

    static boolean turnIntoLava(Level level, BlockPos pos) {
        return level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
    }

    private record Dangers(Level level, BlockPos pos) implements CrucibleProcess.Surroundings {
        @Override
        public void fizz() {
            CrucibleBlockEntity.fizz(level, pos);
        }

        @Override
        public void boilAway(Material material, long amount) {
            fizz();
            if (material.boilingPoint() >= HURTING_VAPOUR) burnEveryone(2 * HeatDamage.burn(material.boilingPoint()));
            if (material.boilingPoint() >= BURNING_VAPOUR) {
                FireSpreader.lightFiercely(level, pos, Math.max(1, FIRES_PER_UNIT * amount / MaterialUnits.UNIT));
            }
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
            spill(temperature, 2);
        }

        boolean spill(long temperature, float damageFactor) {
            fizz();
            if (temperature >= HURTING_VAPOUR) burnEveryone(damageFactor * HeatDamage.burn(temperature));
            FireSpreader.lightFiercely(level, pos, temperature / KELVIN_PER_FIRE);
            return turnIntoLava(level, pos);
        }

        private void burnEveryone(float damage) {
            AABB area = new AABB(pos).inflate(DANGER_RANGE, 0, DANGER_RANGE).expandTowards(0, DANGER_RANGE, 0).expandTowards(0, -1, 0);
            level.getEntitiesOfClass(LivingEntity.class, area).forEach(living -> HeatDamage.apply(living, damage));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.put("contents", SavedMaterials.save(process.contents().amounts()));
        tag.putLong("energy", process.energy());
        tag.putLong("temperature", process.temperature());
        tag.putLong("previous_temperature", process.previousTemperature());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        process.contents().clear();
        process.contents().addAll(SavedMaterials.load(tag.getList("contents", Tag.TAG_COMPOUND)));
        if (tag.contains("temperature")) {
            process.load(tag.getLong("energy"), tag.getLong("temperature"), tag.getLong("previous_temperature"));
        }
    }

    /** Clients only learn what they can see. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("level", displayedLevel);
        tag.putString("surface", SavedMaterials.nameOf(displayedMaterial));
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayedLevel = tag.getInt("level");
        displayedMaterial = SavedMaterials.find(tag.getString("surface"));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
