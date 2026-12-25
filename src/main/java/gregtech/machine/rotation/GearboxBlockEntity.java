package gregtech.machine.rotation;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTRotation;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link GearboxProcess} to the world. */
public final class GearboxBlockEntity extends RotatingBlockEntity implements GearboxProcess.Surroundings, Switchable {
    private static final Direction[] SIDES = Direction.values();
    private static final String GEAR = "gearGt";
    /** A broken gear leaves 9 to 35 pieces of scrap. */
    private static final int LEAST_SCRAP = 9;
    private static final int RANDOM_SCRAP = 27;

    private final GearboxProcess process;
    /** What clients see. On the server, what they were last told. */
    private GearboxLook look = GearboxLook.of(GearSet.EMPTY);

    public GearboxBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.GEARBOX_ENTITY.get(), pos, state);
        process = new GearboxProcess(block().maximumSpeed());
    }

    private GearboxBlock block() {
        return (GearboxBlock) getBlockState().getBlock();
    }

    public GearboxProcess process() {
        return process;
    }

    public GearboxLook look() {
        return look;
    }

    void tick() {
        process.tick(this);
        sendChanges();
    }

    private void sendChanges() {
        GearboxLook current = GearboxLook.of(process);
        if (current.equals(look)) return;
        look = current;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void partsChanged() {
        setChanged();
        sendChanges();
    }

    /**
     * Takes a gear out, or puts one from the inventory in.
     *
     * @return whether that was possible
     */
    boolean changeGear(Direction side, UseOnContext context) {
        Player player = context.getPlayer();
        if (process.hasGear(side.ordinal())) {
            ItemStack gear = gears(1);
            if (!player.getInventory().add(gear)) Block.popResource(level, worldPosition.relative(side), gear);
        } else if (!player.hasInfiniteMaterials() && !takeGear(player.getInventory())) {
            ToolTarget.tell(context, "gearbox.no_gear");
            return false;
        }
        process.changeGear(side.ordinal());
        partsChanged();
        return true;
    }

    private boolean takeGear(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (MaterialItemLookup.contentOf(stack).filter(content ->
                    content.form().name().equals(GEAR) && content.material() == block().material()).isEmpty()) continue;
            stack.shrink(1);
            inventory.setChanged();
            return true;
        }
        return false;
    }

    private ItemStack gears(int count) {
        return MaterialItemLookup.stack(GEAR, block().material(), count);
    }

    void changeAxle(Direction side) {
        process.changeAxle(side.ordinal());
        partsChanged();
    }

    void toggle() {
        process.toggle();
        partsChanged();
    }

    @Override
    public boolean isSwitchedOn() {
        return !process.isJammed();
    }

    /** Covers can jam it, and get it going again. */
    @Override
    public void switchOn(boolean on) {
        if (on != isSwitchedOn()) toggle();
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        if (side == null) return null;
        return (type, speed, packets, simulate) ->
                type == EnergyType.ROTATION ? process.insert(side.ordinal(), speed, packets, simulate, this) : 0;
    }

    @Override
    public long turn(int side, long speed, long packets) {
        return neighbours().insert(SIDES[side], EnergyType.ROTATION, speed, packets);
    }

    @Override
    public void jam() {
        playSound(SoundEvents.ITEM_BREAK);
        setChanged();
    }

    /** One of its gears bursts, and the others fall out. */
    @Override
    public void shatter(int gears) {
        playSound(SoundEvents.ITEM_BREAK);
        if (gears > 0) {
            int scrap = LEAST_SCRAP + level.random.nextInt(RANDOM_SCRAP);
            ItemStack piece = MaterialItemLookup.stack("scrapGt", block().material(), 1);
            for (int left = scrap; left > 0; left -= piece.getMaxStackSize()) {
                Block.popResource(level, worldPosition, piece.copyWithCount(Math.min(left, piece.getMaxStackSize())));
            }
        }
        if (gears > 1) Block.popResource(level, worldPosition, gears(gears - 1));
        partsChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveParts(tag);
        tag.putBoolean("jammed", process.isJammed());
    }

    private void saveParts(CompoundTag tag) {
        tag.putInt("gears", process.gears());
        tag.putInt("axle", process.axle());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getInt("gears"), tag.contains("axle") ? tag.getInt("axle") : GearboxProcess.NO_AXLE, tag.getBoolean("jammed"));
        look = GearboxLook.of(process);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        GearSet parts = new GearSet(process.gears(), process.axle());
        // Empty ones stack with new ones.
        if (!parts.equals(GearSet.EMPTY)) components.set(GTDataComponents.GEARS, parts);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        GearSet parts = components.getOrDefault(GTDataComponents.GEARS, GearSet.EMPTY);
        process.load(parts.gears(), parts.axle(), false);
        look = GearboxLook.of(process);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("gears");
        tag.remove("axle");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveParts(tag);
        tag.putInt("turning", process.turning());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        look = new GearboxLook(new GearSet(tag.getInt("gears"), tag.getInt("axle")), tag.getInt("turning"));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
        // The gears are part of the block's model, which has to be drawn again.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}
