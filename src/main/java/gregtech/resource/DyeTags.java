package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Colourful dusts and gems count as dye, as in the original. */
final class DyeTags {
    /** Those besides the dust that is named after the colour itself. */
    private static final Map<DyeColor, List<String>> DUSTS = new EnumMap<>(Map.of(
            DyeColor.BLACK, List.of("Carbon", "VolcanicAshes"),
            DyeColor.BLUE, List.of("Sodalite", "Lapis", "Azurite"),
            DyeColor.BROWN, List.of("BrownLimonite", "Cocoa", "Chocolate", "Coffee"),
            DyeColor.CYAN, List.of("Lazurite"),
            DyeColor.GRAY, List.of("Graphite", "DarkAshes"),
            DyeColor.GREEN, List.of("Malachite"),
            DyeColor.LIGHT_GRAY, List.of("Ashes"),
            DyeColor.YELLOW, List.of("YellowLimonite")));
    private static final Map<DyeColor, String> GEMS = new EnumMap<>(Map.of(
            DyeColor.BLUE, "Sodalite", DyeColor.CYAN, "Lazurite", DyeColor.GREEN, "Malachite"));

    private DyeTags() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (DyeColor color : DyeColor.values()) {
            JsonArray items = new JsonArray();
            add(items, "dust", nameOf(color));
            DUSTS.getOrDefault(color, List.of()).forEach(material -> add(items, "dust", material));
            if (GEMS.containsKey(color)) add(items, "gem", GEMS.get(color));
            TagFiles.add(files, "tags/item/", color.getTag().location(), items);
        }
    }

    /** Such as LightBlue. */
    private static String nameOf(DyeColor color) {
        StringBuilder name = new StringBuilder();
        for (String word : color.getName().split("_")) name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return name.toString();
    }

    private static void add(JsonArray items, String form, String material) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
        if (stack.isEmpty()) throw new IllegalStateException("There is no " + form + " of " + material);
        items.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
