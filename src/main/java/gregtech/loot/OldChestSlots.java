package gregtech.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.machine.storage.DungeonLoot;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

/**
 * In 1.7.10 every stack of a chest went into a random slot, over whatever was there already. This does the same to the
 * kinds of chests that come from the original, with as many slots as the chest that is being filled. Only the dispensers
 * of jungle temples filled their free slots one after another.
 */
public final class OldChestSlots extends LootModifier {
    public static final MapCodec<OldChestSlots> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, OldChestSlots::new));
    /** Those of vanilla and minecarts have that many. */
    public static final int USUAL_SLOTS = 27;
    private static final ThreadLocal<Integer> SLOTS = new ThreadLocal<>();

    public OldChestSlots(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!DungeonLoot.isOld(context.getQueriedLootTableId())) return loot;
        int slots = slotsAt(context);
        // Dispensers took one stack after another into their free slots.
        if (context.getQueriedLootTableId().equals(BuiltInLootTables.JUNGLE_TEMPLE_DISPENSER.location())) {
            return loot.size() <= slots ? loot : new ObjectArrayList<>(loot.subList(0, slots));
        }
        return land(loot, slots, context.getRandom()::nextInt);
    }

    /** What is left after every stack has landed in one of so many slots. */
    public static ObjectArrayList<ItemStack> land(List<ItemStack> stacks, int slots, IntUnaryOperator random) {
        ItemStack[] chest = new ItemStack[slots];
        for (ItemStack stack : stacks) chest[random.applyAsInt(slots)] = stack;
        ObjectArrayList<ItemStack> left = new ObjectArrayList<>();
        for (ItemStack stack : chest) if (stack != null) left.add(stack);
        return left;
    }

    /** Rolls for something that is not a block with slots, such as the 14 slots that the original rolled one side of a shelf into. */
    public static <T> T withSlots(int slots, Supplier<T> roll) {
        Integer before = SLOTS.get();
        SLOTS.set(slots);
        try {
            return roll.get();
        } finally {
            SLOTS.set(before);
        }
    }

    private static int slotsAt(LootContext context) {
        Integer chosen = SLOTS.get();
        if (chosen != null) return chosen;
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return USUAL_SLOTS;
        BlockPos pos = BlockPos.containing(origin);
        // A vanilla chest only fills its own half, as in 1.7.10.
        if (context.getLevel().getBlockEntity(pos) instanceof Container container) return Math.max(1, container.getContainerSize());
        IItemHandler items = context.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        return items == null || items.getSlots() == 0 ? USUAL_SLOTS : items.getSlots();
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
