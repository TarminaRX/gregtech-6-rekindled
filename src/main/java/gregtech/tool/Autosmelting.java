package gregtech.tool;

import gregtech.GregTech;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/**
 * Fire Aspect III and more smelts what a tool mines, as a furnace would. Logs that no furnace takes become charcoal, one for
 * each. Tools of this mod do it in {@link ToolDrops}, after they changed the drops themselves; this covers every other item.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class Autosmelting {
    private static final int LOWEST_LEVEL = 3;

    private Autosmelting() {}

    static boolean smelts(Level level, ItemStack tool) {
        Holder<Enchantment> fireAspect = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT);
        return !tool.isEmpty() && tool.getEnchantmentLevel(fireAspect) >= LOWEST_LEVEL;
    }

    /** Replaces every drop that can be smelted by what it becomes. */
    static void smelt(ServerLevel level, List<ItemStack> drops) {
        drops.replaceAll(drop -> smelted(level, drop));
    }

    private static ItemStack smelted(ServerLevel level, ItemStack drop) {
        if (drop.isEmpty()) return drop;
        SingleRecipeInput input = new SingleRecipeInput(drop.copyWithCount(1));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
            if (!result.isEmpty()) return result.copyWithCount(result.getCount() * drop.getCount());
        }
        return drop.is(ItemTags.LOGS) ? new ItemStack(Items.CHARCOAL, drop.getCount()) : drop;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player)) return;
        ItemStack tool = player.getMainHandItem();
        if (tool.getItem() instanceof MaterialToolItem || !smelts(event.getLevel(), tool)) return;
        for (ItemEntity drop : event.getDrops()) drop.setItem(smelted(event.getLevel(), drop.getItem()));
    }
}
