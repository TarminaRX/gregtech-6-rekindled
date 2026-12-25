package gregtech.worldgen.dungeon;

import gregtech.GregTech;
import gregtech.block.litter.RockBlockEntity;
import gregtech.block.misc.CoinBlockEntity;
import gregtech.block.misc.CoinData;
import gregtech.block.misc.LaidItemsBlockEntity;
import gregtech.block.misc.LaidKind;
import gregtech.loot.ZpmSource;
import gregtech.machine.storage.ContainerBlockEntity;
import gregtech.machine.storage.DungeonLoot;
import gregtech.machine.storage.SafeBlockEntity;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.machine.storage.shelf.BookshelfBlockEntity;
import gregtech.machine.tank.BarrelContents;
import gregtech.material.MaterialCatalog;
import gregtech.paint.Paintables;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds the original's machines of a dungeon, with everything that they were placed with: which way they face, paint, what lies
 * in them, treasure for the first visitor, the number of the key that opens a safe, fluids, the shape of a mold and so on. The
 * data goes in the way the block entity saves it, so it arrives at clients and in saved worlds like any other.
 */
final class OldMachines {
    private static final String PAINT = GregTech.MOD_ID + ":paint";
    private static final String ATTACHMENTS = "neoforge:attachments";
    /** Bits of the sides of a pipe that are open: down, up, north, south, west, east. */
    private static final Direction[] PIPE_SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final int ZPM = 14999, COIN = 32700, ROCK = 32074;
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();

    private OldMachines() {}

    /** @return null if this mod does not have it yet */
    static @Nullable Block blockOf(int id) {
        for (LaidKind kind : LaidKind.values()) if (kind.originalNumber() == id) return GTMiscBlocks.laidItems().get(kind).get();
        if (id == COIN) return GTMiscBlocks.COIN.get();
        if (id == ROCK) return GTPlacedRocks.PLACED_ROCK.get();
        for (Item item : OldItems.find(OldItems.MACHINES, id)) if (item instanceof BlockItem block) return block.getBlock();
        if (MISSING.add("machine " + id)) GregTech.LOGGER.warn("Dungeons need the machine with the number {}, which does not exist yet", id);
        return null;
    }

    static void place(WorldGenLevel level, BlockPos pos, OldPlacement.Machine machine, Dungeon dungeon, long lootSeed) {
        OldTag data = machine.data();
        if (machine.id() == ZPM) {
            ZpmSource.place(level, pos, data.getInt(DungeonRoom.NBT_ACTIVE_ENERGY) != 0);
            return;
        }
        Block block = blockOf(machine.id());
        if (block == null) return;
        BlockState state = stateOf(block.defaultBlockState(), data);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) return;
        HolderLookup.Provider registries = level.registryAccess();

        if (entity instanceof LaidItemsBlockEntity laid && data.get(DungeonRoom.NBT_VALUE) instanceof OldStack stack) {
            laid.setStack(DungeonStacks.of(stack, dungeon));
        }
        if (entity instanceof RockBlockEntity rock && data.get(DungeonRoom.NBT_VALUE) instanceof OldStack stack) {
            rock.setRock(DungeonStacks.of(stack, dungeon));
        }
        if (entity instanceof ContainerBlockEntity container && data.has(DungeonRoom.LOOT)) {
            ResourceKey<LootTable> table = loot(data.getString(DungeonRoom.LOOT));
            if (table != null) container.setLoot(new SeededContainerLoot(table, lootSeed));
        }
        if (entity instanceof SafeBlockEntity safe && data.get(DungeonRoom.NBT_KEY) instanceof OldTag.KeyNumber key) {
            safe.setKey(dungeon.keyNumbers()[key.index()]);
        }
        if (entity instanceof BookshelfBlockEntity shelf && (data.has(DungeonRoom.LOOT_FRONT) || data.has(DungeonRoom.LOOT_BACK))) {
            shelf.setLoot(loot(data.getString(DungeonRoom.LOOT_FRONT)), loot(data.getString(DungeonRoom.LOOT_BACK)));
        }
        if (entity instanceof MassStorageBlockEntity storage) {
            for (Object entry : data.getList(DungeonRoom.NBT_INV_LIST)) {
                if (!(entry instanceof OldStack old)) continue;
                ItemStack stack = DungeonStacks.of(old, dungeon);
                for (int left = stack.getCount(); left > 0 && !stack.isEmpty(); ) {
                    int taken = storage.insert(stack.copyWithCount(Math.min(left, stack.getMaxStackSize())), false);
                    if (taken <= 0) break;
                    left -= taken;
                }
            }
        }

        CompoundTag saved = entity.saveWithoutMetadata(registries);
        boolean changed = false;
        if (data.getInt(DungeonRoom.NBT_PAINTED) != 0 && Paintables.contains(block)) {
            CompoundTag attachments = saved.getCompound(ATTACHMENTS);
            attachments.put(PAINT, IntTag.valueOf(data.getInt(DungeonRoom.NBT_COLOR) & 0xFFFFFF));
            saved.put(ATTACHMENTS, attachments);
            changed = true;
        }
        if (data.has(DungeonRoom.NBT_INV_LIST) && !(entity instanceof MassStorageBlockEntity)) changed |= putItems(saved, data.getList(DungeonRoom.NBT_INV_LIST), dungeon, registries);
        if (data.get(DungeonRoom.NBT_TANK) instanceof OldTag tank) changed |= putFluid(saved, tank, registries);
        if (data.has("gt.mold")) {
            saved.putInt("shape", data.getInt("gt.mold"));
            changed = true;
        }
        if (entity instanceof CoinBlockEntity) {
            CoinData.CODEC.encodeStart(NbtOps.INSTANCE, CoinData.ancient(MaterialCatalog.get().material(data.getString("gt.material"))))
                    .ifSuccess(coin -> saved.put("coin", coin));
            int[] piles = new int[CoinBlockEntity.PILES];
            for (int pile = 0; pile < piles.length; pile++) piles[pile] = Math.min(CoinBlockEntity.HIGHEST_PILE, data.getInt("gt.coin.stacksize." + pile));
            saved.put("piles", new IntArrayTag(piles));
            changed = true;
        }
        if (changed) entity.loadWithComponents(saved, registries);
        entity.setChanged();
    }

    private static @Nullable ResourceKey<LootTable> loot(@Nullable String oldName) {
        if (oldName == null || oldName.isEmpty()) return null;
        DungeonLoot.Kind kind = DungeonLoot.byOldName().get(oldName);
        if (kind == null && MISSING.add("loot " + oldName)) GregTech.LOGGER.warn("Dungeons need the treasure {}, which does not exist yet", oldName);
        return kind == null ? null : kind.table();
    }

    /** Which way it faces, and for pipes which sides are open. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState stateOf(BlockState state, OldTag data) {
        if (data.has(DungeonRoom.NBT_FACING)) {
            Direction facing = Direction.from3DDataValue(data.getInt(DungeonRoom.NBT_FACING));
            for (Property<?> property : state.getProperties()) {
                if (property instanceof DirectionProperty direction && property.getName().equals("facing") && direction.getPossibleValues().contains(facing)) {
                    state = state.setValue(direction, facing);
                }
            }
        }
        if (data.has(DungeonRoom.NBT_CONNECTION)) {
            int open = data.getInt(DungeonRoom.NBT_CONNECTION);
            for (int bit = 0; bit < PIPE_SIDES.length; bit++) {
                BooleanProperty side = PipeBlock.PROPERTY_BY_DIRECTION.get(PIPE_SIDES[bit]);
                if (state.hasProperty(side)) state = state.setValue(side, (open & 1 << bit) != 0);
            }
        }
        return state;
    }

    /** Into the inventory that the block entity saves, whatever it calls it. */
    private static boolean putItems(CompoundTag saved, List<Object> entries, Dungeon dungeon, HolderLookup.Provider registries) {
        for (String name : new String[] {"inventory", "slots"}) {
            if (!saved.contains(name)) continue;
            CompoundTag inventory = saved.getCompound(name);
            ItemStackHandler handler = new ItemStackHandler(inventory.getInt("Size"));
            handler.deserializeNBT(registries, inventory);
            for (Object entry : entries) {
                if (entry instanceof OldStack old && old.slot() >= 0 && old.slot() < handler.getSlots()) {
                    ItemStack stack = DungeonStacks.of(old, dungeon);
                    if (!stack.isEmpty()) handler.setStackInSlot(old.slot(), stack);
                }
            }
            saved.put(name, handler.serializeNBT(registries));
            return true;
        }
        if (saved.contains("Items")) {
            NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
            for (Object entry : entries) {
                if (entry instanceof OldStack old && old.slot() >= 0 && old.slot() < items.size()) items.set(old.slot(), DungeonStacks.of(old, dungeon));
            }
            ContainerHelper.saveAllItems(saved, items, registries);
            return true;
        }
        return false;
    }

    /** Into the tank that the block entity saves, whatever it calls it. */
    private static boolean putFluid(CompoundTag saved, OldTag tank, HolderLookup.Provider registries) {
        Fluid fluid;
        try {
            fluid = GTFluids.get(tank.getString("FluidName"));
        } catch (IllegalArgumentException unknown) {
            fluid = Fluids.EMPTY;
        }
        if (fluid == Fluids.EMPTY) {
            if (MISSING.add("fluid " + tank.getString("FluidName"))) GregTech.LOGGER.warn("Dungeons need the fluid {}, which does not exist yet", tank.getString("FluidName"));
            return false;
        }
        FluidStack stack = new FluidStack(fluid, tank.getInt("Amount"));
        if (saved.contains("fluid")) {
            saved.put("fluid", stack.saveOptional(registries));
            return true;
        }
        if (saved.contains("contents")) {
            BarrelContents contents = new BarrelContents(SimpleFluidContent.copyOf(stack.copyWithAmount(1)), stack.getAmount(), false, false, 0);
            saved.put("contents", BarrelContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents).getOrThrow());
            return true;
        }
        return false;
    }
}
