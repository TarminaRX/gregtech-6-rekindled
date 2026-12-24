package gregtech.machine.burningbox;

import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What vanilla fuels are made of, which decides the ashes they leave.
 *
 * <p>The amounts are those of the original's {@code LoaderItemData} and {@code WoodDictionary}. Tags cover wood that is
 * newer than the exported {@code item-contents.json}. Wood of any kind counts as plain wood, because all kinds of the original burn alike.
 */
final class FuelContents {
    private static final long UNIT = MaterialUnits.UNIT;

    private static final Map<Item, List<MaterialAmount>> BY_ITEM = Map.ofEntries(
            Map.entry(Items.COAL_BLOCK, List.of(new MaterialAmount("Coal", 9 * UNIT))),
            Map.entry(Items.LADDER, wood(3 * (UNIT / 7))),
            Map.entry(Items.BOWL, wood(UNIT)),
            Map.entry(Items.CHEST, wood(8 * UNIT)),
            Map.entry(Items.TRAPPED_CHEST, wood(9 * UNIT)),
            Map.entry(Items.CRAFTING_TABLE, wood(4 * UNIT)),
            Map.entry(Items.NOTE_BLOCK, wood(8 * UNIT)),
            Map.entry(Items.JUKEBOX, wood(8 * UNIT)),
            Map.entry(Items.DEAD_BUSH, wood(UNIT)),
            Map.entry(Items.BOOKSHELF, List.of(new MaterialAmount("Paper", 9 * UNIT), new MaterialAmount("Wood", 6 * UNIT))),
            Map.entry(Items.WOODEN_SWORD, wood(headAmount("toolHeadSword") + UNIT / 2)),
            Map.entry(Items.WOODEN_PICKAXE, wood(headAmount("toolHeadPickaxe") + UNIT)),
            Map.entry(Items.WOODEN_SHOVEL, wood(headAmount("toolHeadShovel") + UNIT)),
            Map.entry(Items.WOODEN_AXE, wood(headAmount("toolHeadAxe") + UNIT)),
            Map.entry(Items.WOODEN_HOE, wood(headAmount("toolHeadHoe") + UNIT)));

    private static final Map<TagKey<Item>, List<MaterialAmount>> BY_TAG = new LinkedHashMap<>();

    static {
        BY_TAG.put(ItemTags.LOGS, List.of(new MaterialAmount("Wood", 8 * UNIT), new MaterialAmount("Bark", UNIT)));
        BY_TAG.put(ItemTags.PLANKS, wood(UNIT));
        BY_TAG.put(ItemTags.WOODEN_SLABS, wood(UNIT / 2));
        BY_TAG.put(ItemTags.WOODEN_STAIRS, wood(3 * (UNIT / 4)));
        BY_TAG.put(ItemTags.WOODEN_BUTTONS, wood(UNIT));
        BY_TAG.put(ItemTags.WOODEN_PRESSURE_PLATES, wood(2 * UNIT));
        BY_TAG.put(ItemTags.WOODEN_FENCES, wood(3 * (UNIT / 2)));
        BY_TAG.put(ItemTags.FENCE_GATES, wood(4 * UNIT));
        BY_TAG.put(ItemTags.WOODEN_TRAPDOORS, wood(3 * UNIT));
        BY_TAG.put(ItemTags.WOODEN_DOORS, wood(2 * UNIT));
        BY_TAG.put(ItemTags.SIGNS, wood(2 * UNIT));
        BY_TAG.put(ItemTags.BOATS, wood(5 * UNIT));
    }

    private FuelContents() {}

    /** The materials in one piece, or an empty list if nothing is known about it. */
    static List<MaterialAmount> of(ItemStack stack) {
        List<MaterialAmount> known = BY_ITEM.get(stack.getItem());
        if (known != null) return known;
        for (Map.Entry<TagKey<Item>, List<MaterialAmount>> entry : BY_TAG.entrySet()) {
            if (stack.is(entry.getKey())) return entry.getValue();
        }
        return MaterialItemLookup.contentOf(stack)
                .map(content -> List.of(new MaterialAmount(content.material().name(), content.form().amount())))
                .orElse(List.of());
    }

    private static List<MaterialAmount> wood(long amount) {
        return List.of(new MaterialAmount("Wood", amount));
    }

    private static long headAmount(String form) {
        return MaterialCatalog.get().form(form).amount();
    }
}
