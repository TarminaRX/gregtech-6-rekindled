package gregtech.machine.storage;

import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/** The contents of a chest, and how many players look inside. */
public final class ChestBlockEntity extends ContainerBlockEntity implements LidBlockEntity {
    private static final int VISITORS_EVENT = 1;
    private static final String TRAPPED = "trapped";
    private static final List<Vec3> EXPERIENCE = List.of(new Vec3(0.4, 1.25, 0.4), new Vec3(0.4, 1.25, 0.6),
            new Vec3(0.5, 1.35, 0.5), new Vec3(0.6, 1.25, 0.4), new Vec3(0.6, 1.25, 0.6));

    private final ChestLidController lid = new ChestLidController();
    private final ContainerOpenersCounter visitors = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            playSound(SoundEvents.CHEST_OPEN);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            playSound(SoundEvents.CHEST_CLOSE);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {
            level.blockEvent(pos, state.getBlock(), VISITORS_EVENT, now);
            if (isTrapped && before != now) updateRedstone();
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof SlotsMenu menu && menu.isOf(ChestBlockEntity.this);
        }
    };
    private boolean isTrapped;

    public ChestBlockEntity(BlockPos pos, BlockState state) {
        super(GTStorage.CHEST_ENTITY.get(), pos, state, ((ChestBlock) state.getBlock()).slots());
    }

    /** Pipes and hoppers can do everything from everywhere, but do not see treasure that nobody has found yet. */
    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return inventory();
    }

    // Visitors

    void open(Player player) {
        createLoot();
        SlotsMenu.open(player, this, SlotsMenu.Layout.CHEST, 0);
    }

    @Override
    public void onOpened(Player player) {
        if (!isRemoved() && !player.isSpectator()) visitors.incrementOpeners(player, level, worldPosition, getBlockState());
    }

    @Override
    public void onClosed(Player player) {
        if (!isRemoved() && !player.isSpectator()) visitors.decrementOpeners(player, level, worldPosition, getBlockState());
    }

    void countVisitors() {
        if (!isRemoved()) visitors.recheckOpeners(level, worldPosition, getBlockState());
    }

    /** A trapped one gives redstone while somebody looks inside. Only those in dungeons are. */
    public void setTrapped(boolean trapped) {
        isTrapped = trapped;
        setChanged();
    }

    boolean isTriggered() {
        return isTrapped && visitors.getOpenerCount() > 0;
    }

    private void updateRedstone() {
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        for (Direction side : Direction.values()) level.updateNeighborsAt(worldPosition.relative(side), getBlockState().getBlock());
    }

    private void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        if (id != VISITORS_EVENT) return super.triggerEvent(id, parameter);
        lid.shouldBeOpen(parameter > 0);
        return true;
    }

    void moveLid() {
        lid.tickLid();
    }

    @Override
    public float getOpenNess(float partialTick) {
        return lid.getOpenness(partialTick);
    }

    // Contents

    @Override
    protected void fill(ServerLevel level, SeededContainerLoot loot) {
        List<Integer> free = new ArrayList<>(IntStream.range(0, inventory().getSlots())
                .filter(slot -> inventory().getStackInSlot(slot).isEmpty()).boxed().toList());
        RandomSource random = level.random;
        Collections.shuffle(free, new Random(random.nextLong()));
        for (ItemStack stack : DungeonLoot.roll(level, worldPosition, loot.lootTable(), loot.seed())) {
            if (free.isEmpty()) ChestBlock.popResource(level, worldPosition.above(), stack);
            else inventory().setStackInSlot(free.removeLast(), stack);
        }
        EXPERIENCE.forEach(place -> level.addFreshEntity(new ExperienceOrb(level, worldPosition.getX() + place.x, worldPosition.getY() + place.y,
                worldPosition.getZ() + place.z, 5 + random.nextInt(5) + random.nextInt(5))));
    }

    /**
     * Moves as much as possible to a player: first onto stacks that they have already, and then into their bag. What
     * is hard to replace only comes along when there is nothing else left.
     *
     * @return how many items moved
     */
    int emptyInto(Player player) {
        createLoot();
        int moved = 0;
        for (int target = 0; target < Inventory.INVENTORY_SIZE; target++) {
            if (!player.getInventory().getItem(target).isEmpty()) moved += moveInto(player, target, stack -> true);
        }
        moved += moveIntoBag(player, stack -> stack.isStackable() && isPlain(stack));
        if (moved == 0) moved = moveIntoBag(player, ItemStack::isStackable);
        if (moved == 0) moved = moveIntoBag(player, stack -> !isPlain(stack));
        if (moved == 0) moved = moveIntoBag(player, stack -> true);
        if (moved > 0) player.inventoryMenu.broadcastChanges();
        return moved;
    }

    private static boolean isPlain(ItemStack stack) {
        return stack.getComponentsPatch().isEmpty();
    }

    private int moveIntoBag(Player player, Predicate<ItemStack> filter) {
        int moved = 0;
        for (int target = Inventory.getSelectionSize(); target < Inventory.INVENTORY_SIZE; target++) moved += moveInto(player, target, filter);
        return moved;
    }

    private int moveInto(Player player, int target, Predicate<ItemStack> filter) {
        Inventory bag = player.getInventory();
        int moved = 0;
        for (int slot = 0; slot < inventory().getSlots(); slot++) {
            ItemStack stack = inventory().getStackInSlot(slot);
            ItemStack present = bag.getItem(target);
            if (stack.isEmpty() || !filter.test(stack) || !present.isEmpty() && !ItemStack.isSameItemSameComponents(present, stack)) continue;
            int count = Math.min(stack.getCount(), stack.getMaxStackSize() - present.getCount());
            if (count <= 0) continue;
            ItemStack taken = inventory().extractItem(slot, count, false);
            bag.setItem(target, taken.copyWithCount(present.getCount() + taken.getCount()));
            moved += taken.getCount();
        }
        return moved;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (isTrapped) tag.putBoolean(TRAPPED, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        isTrapped = tag.getBoolean(TRAPPED);
    }
}
