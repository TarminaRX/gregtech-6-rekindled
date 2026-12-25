package gregtech.machine.basic;

import gregtech.machine.MachineInventory;
import gregtech.registry.GTMachines;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

import java.util.List;

/** The slots and the progress bar of a basic machine. */
public final class BasicMachineMenu extends AbstractContainerMenu {
    /** Minecraft sends these values as 16 bits. */
    public static final int FULL_PROGRESS = Short.MAX_VALUE;
    private static final int NO_JOB = -1;
    private static final int PLAYER_INVENTORY_Y = 84;
    private static final int SLOT_SIZE = 18;
    /** Between the inputs and the outputs, below the progress bar. */
    private static final int PLAN_X = 80;
    private static final int PLAN_Y = 43;

    private final BasicMachineBlockEntity machine;
    private final BasicMachineBlock block;
    private final ContainerLevelAccess access;
    private final int inputSlots;
    private final int machineSlots;
    /** Pictures of what is in the tanks. The client gets them like items. */
    private final SimpleContainer tanks;
    private final DataSlot progress;

    public BasicMachineMenu(int id, Inventory playerInventory, BasicMachineBlockEntity machine) {
        super(GTMachines.BASIC_MACHINE_MENU.get(), id);
        this.machine = machine;
        this.block = (BasicMachineBlock) machine.getBlockState().getBlock();
        this.access = ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos());
        this.inputSlots = machine.inventory().inputSlots();
        this.machineSlots = machine.inventory().getSlots();
        addMachineSlots(machine.inventory());
        if (machine.inventory().hasPlanSlot()) addPlanSlot(machine.inventory());
        addPlayerSlots(playerInventory);
        this.tanks = addTankPictures();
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

    public BasicMachineBlock machineBlock() {
        return block;
    }

    /** The slot for the main result. Machines that only make fluids show their first output tank there. */
    public Slot firstOutputSlot() {
        if (inputSlots < machineSlots) return slots.get(inputSlots);
        return slots.get(slots.size() - block.type().recipes().settings().fluidOutputSlots());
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
            SlotLayout.Position position = block.type().inputPositions().get(i);
            addSlot(new SlotItemHandler(inventory, i, position.x(), position.y()));
        }
        for (int i = 0; i < inventory.outputSlots(); i++) {
            SlotLayout.Position position = block.type().outputPositions().get(i);
            addSlot(new SlotItemHandler(inventory, inventory.outputSlot(i), position.x(), position.y()) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
    }

    /** Only USB sticks fit in there. */
    private void addPlanSlot(MachineInventory inventory) {
        addSlot(new SlotItemHandler(inventory, inventory.planSlot(), PLAN_X, PLAN_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return block.type().recipes().isPlan(stack);
            }
        });
    }

    private SimpleContainer addTankPictures() {
        List<SlotLayout.Position> positions = block.type().tankPositions();
        SimpleContainer pictures = new SimpleContainer(positions.size());
        for (int i = 0; i < positions.size(); i++) {
            addSlot(new Slot(pictures, i, positions.get(i).x(), positions.get(i).y()) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        return pictures;
    }

    @Override
    public void broadcastChanges() {
        List<ItemStack> contents = machine.tanks().display();
        for (int i = 0; i < contents.size(); i++) tanks.setItem(i, contents.get(i));
        super.broadcastChanges();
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
                ? moveItemStackTo(stack, machineSlots, slots.size() - tanks.getContainerSize(), true)
                : machine.inventory().hasPlanSlot() && moveItemStackTo(stack, machineSlots - 1, machineSlots, false)
                        || moveItemStackTo(stack, 0, inputSlots, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, block);
    }
}
