package gregtech.machine.basic;

import gregtech.machine.MachineInventory;
import gregtech.machine.basic.BasicMachineType.SlotPosition;
import gregtech.registry.GTMachines;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** The slots and the progress bar of a basic machine. */
public final class BasicMachineMenu extends AbstractContainerMenu {
    /** Minecraft sends these values as 16 bits. */
    public static final int FULL_PROGRESS = Short.MAX_VALUE;
    private static final int NO_JOB = -1;
    private static final int PLAYER_INVENTORY_Y = 84;
    private static final int SLOT_SIZE = 18;

    private final BasicMachineBlockEntity machine;
    private final BasicMachineBlock block;
    private final ContainerLevelAccess access;
    private final int inputSlots;
    private final int machineSlots;
    private final DataSlot progress;

    public BasicMachineMenu(int id, Inventory playerInventory, BasicMachineBlockEntity machine) {
        super(GTMachines.BASIC_MACHINE_MENU.get(), id);
        this.machine = machine;
        this.block = (BasicMachineBlock) machine.getBlockState().getBlock();
        this.access = ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos());
        this.inputSlots = machine.inventory().inputSlots();
        this.machineSlots = machine.inventory().getSlots();
        addMachineSlots(machine.inventory());
        addPlayerSlots(playerInventory);
        this.progress = addDataSlot(machine.getLevel().isClientSide ? DataSlot.standalone() : progressOf(machine));
    }

    /** Called on the client, which only knows where the machine is. */
    public static BasicMachineMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf data) {
        BasicMachineBlockEntity machine = (BasicMachineBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos());
        if (machine == null) throw new IllegalStateException("The machine is gone");
        return new BasicMachineMenu(id, playerInventory, machine);
    }

    public BasicMachineBlockEntity machine() {
        return machine;
    }

    public BasicMachineType machineType() {
        return block.type();
    }

    public Slot firstOutputSlot() {
        return slots.get(inputSlots);
    }

    /** From 0 to {@link #FULL_PROGRESS}, or negative without a job. */
    public int progress() {
        return progress.get();
    }

    private static DataSlot progressOf(BasicMachineBlockEntity machine) {
        return new DataSlot() {
            @Override
            public int get() {
                if (machine.justFinished()) return FULL_PROGRESS;
                return machine.process().hasJob() ? machine.process().scaledProgress(FULL_PROGRESS) : NO_JOB;
            }

            @Override
            public void set(int value) {}
        };
    }

    private void addMachineSlots(MachineInventory inventory) {
        for (int i = 0; i < inventory.inputSlots(); i++) {
            SlotPosition position = block.type().inputPositions().get(i);
            addSlot(new SlotItemHandler(inventory, i, position.x(), position.y()));
        }
        for (int i = 0; i < inventory.outputSlots(); i++) {
            SlotPosition position = block.type().outputPositions().get(i);
            addSlot(new SlotItemHandler(inventory, inventory.outputSlot(i), position.x(), position.y()) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
    }

    private void addPlayerSlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column,
                        8 + column * SLOT_SIZE, PLAYER_INVENTORY_Y + row * SLOT_SIZE));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * SLOT_SIZE, PLAYER_INVENTORY_Y + 58));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < machineSlots
                ? moveItemStackTo(stack, machineSlots, slots.size(), true)
                : moveItemStackTo(stack, 0, inputSlots, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, block);
    }
}
