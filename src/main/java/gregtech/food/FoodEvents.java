package gregtech.food;

import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.food.FoodStat.Doses;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFood;
import gregtech.registry.OldItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What eating the items of vanilla does to players besides filling their stomach. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class FoodEvents {
    /** @param meta damage value in the original, or "any" */
    private record Dose(String item, JsonPrimitive meta, List<Integer> doses) {}

    private FoodEvents() {}

    /** Looked up late, because all items have to be there. */
    private static final class Lookup {
        static final Map<Item, Doses> VANILLA = new HashMap<>();

        static {
            for (Dose dose : ReferenceDataLoader.read("food-doses.json", new TypeToken<List<Dose>>() {})) {
                int meta = dose.meta.getAsString().equals("any") ? OldItems.ANY_META : dose.meta.getAsInt();
                List<Integer> all = dose.doses;
                Doses doses = new Doses(all.get(0), all.get(1), all.get(2), all.get(3), all.get(4), all.get(5));
                OldItems.find(dose.item, meta).stream().filter(item -> item.components().has(DataComponents.FOOD)).forEach(item -> VANILLA.put(item, doses));
            }
            // Newer than the original. Meat counts like the kinds that other mods had then, and sweet things like the original's own.
            Doses mutton = new Doses(0, 0, 0, 0, 16, 0);
            Doses rabbit = new Doses(0, 0, 0, 0, 12, 0);
            Doses berry = new Doses(0, 0, 0, 8, 0, 0);
            VANILLA.put(Items.MUTTON, mutton);
            VANILLA.put(Items.COOKED_MUTTON, mutton);
            VANILLA.put(Items.RABBIT, rabbit);
            VANILLA.put(Items.COOKED_RABBIT, rabbit);
            VANILLA.put(Items.SWEET_BERRIES, berry);
            VANILLA.put(Items.GLOW_BERRIES, berry);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void afterEating(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Item item = event.getItem().getItem();
        Doses doses = Lookup.VANILLA.get(item);
        if (doses != null) Eating.absorb(player, doses);
        if (item == Items.APPLE) {
            ItemStack core = GTFood.appleCore();
            if (event.getResultStack().isEmpty()) event.setResultStack(core);
            else if (!player.getInventory().add(core)) player.drop(core, false);
        }
    }
}
