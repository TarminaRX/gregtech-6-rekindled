package gregtech.machine.storage;

import gregtech.cover.MachineStatus;
import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.AutomationAccess;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/** One slot for each piece of armor, from the boots to the helmet. */
public class LockerBlockEntity extends ContainerBlockEntity implements MachineStatus {
    private static final List<EquipmentSlot> PIECES = List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);

    /** A locker that takes every kind of energy from every side, and wastes none. */
    public static final class Charging extends LockerBlockEntity implements EnergyReceiver {
        public Charging(BlockPos pos, BlockState state) {
            super(GTStorage.CHARGING_LOCKER_ENTITY.get(), pos, state);
        }

        public EnergyReceiver energyReceiver(@Nullable Direction side) {
            return this;
        }

        @Override
        public boolean takes(EnergyType type) {
            return true;
        }

        @Override
        public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
            long used = 0;
            for (int slot = 0; slot < PIECES.size() && used < packets; slot++) {
                ItemStack stack = inventory().getStackInSlot(slot);
                if (stack.getItem() instanceof EnergyItem item) used += item.insert(stack, type, packetSize, packets - used, simulate);
            }
            if (used > 0 && !simulate) setChanged();
            return used;
        }

        @Override
        public boolean isWorking() {
            return super.isWorking() && IntStream.range(0, PIECES.size()).mapToObj(slot -> inventory().getStackInSlot(slot))
                    .allMatch(stack -> !(stack.getItem() instanceof EnergyItem item) || item.stored(stack) >= item.capacity(stack));
        }
    }

    private final IItemHandler automation = new AutomationAccess(inventory(), (slot, stack) -> fits(stack, slot), slot -> true);

    public LockerBlockEntity(BlockPos pos, BlockState state) {
        this(GTStorage.LOCKER_ENTITY.get(), pos, state);
    }

    protected LockerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, PIECES.size());
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return automation;
    }

    private static boolean fits(ItemStack stack, int slot) {
        Equipable equipable = Equipable.get(stack);
        return equipable != null && equipable.getEquipmentSlot() == PIECES.get(slot);
    }

    void swap(Player player) {
        boolean changed = false;
        for (int slot = 0; slot < PIECES.size(); slot++) {
            ItemStack stored = inventory().getStackInSlot(slot);
            ItemStack worn = player.getItemBySlot(PIECES.get(slot));
            if (stored.isEmpty() && worn.isEmpty() || !stored.isEmpty() && !stored.canEquip(PIECES.get(slot), player)) continue;
            // Curses are newer than the original. A locker does not lift them.
            if (!player.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            inventory().setStackInSlot(slot, worn);
            player.setItemSlot(PIECES.get(slot), stored);
            changed = true;
        }
        if (changed) level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 1);
    }

    @Override
    public boolean couldWork() {
        return IntStream.range(0, PIECES.size()).anyMatch(slot -> !inventory().getStackInSlot(slot).isEmpty());
    }

    @Override
    public boolean isWorking() {
        return couldWork();
    }

    @Override
    public boolean hasSucceeded() {
        return isWorking();
    }
}
