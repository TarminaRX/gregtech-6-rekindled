package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dirty ore and dust that lie in a cauldron of water get clean, one piece at a time, and each piece takes a third of the
 * water. Crushed ore sometimes leaves a tiny pile of a byproduct as well. {@code OreDictListenerItem_Washing}.
 */
@EventBusSubscriber(modid = "gregtech")
public final class CauldronWashing {
    /**
     * @param result      what one piece becomes
     * @param chance      one in this many pieces leaves no byproduct
     * @param byproduct   the form of the byproduct, or null
     */
    private record Washing(String result, int chance, String byproduct) {}

    private static final Map<String, Washing> BY_FORM = Map.of(
            "crushed", new Washing("crushedPurified", 2, "crushedPurifiedTiny"),
            "dustImpure", new Washing("dust", 1, null),
            "dustPure", new Washing("dust", 1, null),
            "dustRefined", new Washing("dust", 1, null));
    /** The item is this far into the block it lies in. */
    private static final double SINKS_IN = 0.25;
    private static final int PICKUP_DELAY = 40;

    private CauldronWashing() {}

    public static boolean washes(MaterialForm form) {
        return BY_FORM.containsKey(form.name());
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && !item.level().isClientSide && item.isAlive()) wash(item);
    }

    /** @return whether a piece was washed */
    static boolean wash(ItemEntity item) {
        ItemStack stack = item.getItem();
        Optional<MaterialItemLookup.Content> content = MaterialItemLookup.contentOf(stack);
        if (content.isEmpty()) return false;
        Washing washing = BY_FORM.get(content.get().form().name());
        if (washing == null) return false;
        Level level = item.level();
        BlockPos pos = BlockPos.containing(item.getX(), item.getY() - SINKS_IN, item.getZ());
        BlockState cauldron = level.getBlockState(pos);
        if (!cauldron.is(Blocks.WATER_CAULDRON)) return false;
        Material material = content.get().material();
        ItemStack result = MaterialItemLookup.stack(washing.result(), material, 1);
        if (result.isEmpty()) return false;
        LayeredCauldronBlock.lowerFillLevel(cauldron, level, pos);
        RandomSource random = level.getRandom();
        if (washing.byproduct() != null && random.nextInt(washing.chance()) > 0) {
            ItemStack byproduct = MaterialItemLookup.stack(washing.byproduct(), byproductOf(material, random), 1);
            if (!byproduct.isEmpty()) drop(item, byproduct);
        }
        drop(item, result);
        item.setDeltaMovement(Vec3.ZERO);
        item.setPos(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5);
        if (stack.getCount() > 1) {
            item.setItem(stack.copyWithCount(stack.getCount() - 1));
            item.setPickUpDelay(PICKUP_DELAY);
        } else {
            item.discard();
        }
        return true;
    }

    /** {@code UT.Code.select}: one of the byproducts, or the material itself if it has none. */
    private static Material byproductOf(Material material, RandomSource random) {
        List<String> byproducts = material.byproducts();
        if (byproducts.isEmpty()) return material;
        return MaterialCatalog.get().material(byproducts.get(random.nextInt(byproducts.size())));
    }

    private static void drop(ItemEntity near, ItemStack stack) {
        near.level().addFreshEntity(new ItemEntity(near.level(), near.getX(), near.getY(), near.getZ(), stack));
    }
}
