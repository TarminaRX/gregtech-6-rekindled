package gregtech.config;

import gregtech.GregTech;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The setting SmallerVanillaToolDurability: vanilla's tools of 1.7.10 wear out much sooner. Netherite is newer and stays as it is. */
@EventBusSubscriber(modid = GregTech.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class VanillaToolDurability {
    private VanillaToolDurability() {}

    @SubscribeEvent
    static void modify(ModifyDefaultComponentsEvent event) {
        durabilities().forEach((item, durability) -> event.modify(item, builder -> builder.set(DataComponents.MAX_DAMAGE, durability)));
    }

    /** What the original gives each tool, or nothing without the setting. */
    static Map<Item, Integer> durabilities() {
        Map<Item, Integer> durabilities = new LinkedHashMap<>();
        if (!GTConfig.Startup.SMALLER_VANILLA_TOOL_DURABILITY.get()) return durabilities;
        add(durabilities, 8, Items.WOODEN_SWORD, Items.WOODEN_PICKAXE, Items.WOODEN_SHOVEL, Items.WOODEN_AXE, Items.WOODEN_HOE);
        add(durabilities, 16, Items.STONE_SWORD, Items.STONE_PICKAXE, Items.STONE_SHOVEL, Items.STONE_AXE, Items.STONE_HOE);
        add(durabilities, 32, Items.GOLDEN_SWORD, Items.GOLDEN_PICKAXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_AXE, Items.GOLDEN_HOE);
        add(durabilities, 128, Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_SHOVEL, Items.IRON_AXE, Items.IRON_HOE);
        add(durabilities, 512, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_AXE, Items.DIAMOND_HOE);
        return durabilities;
    }

    private static void add(Map<Item, Integer> durabilities, int durability, Item... items) {
        for (Item item : List.of(items)) durabilities.put(item, durability);
    }
}
