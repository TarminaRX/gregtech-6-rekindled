package gregtech.worldgen.dungeon;

import gregtech.material.MaterialCatalog;

import javax.annotation.Nullable;

/**
 * An item as the original named it, by its old name and damage value.
 *
 * @param slot      where it lies in an inventory, or -1
 * @param key       which of the five keys of the dungeon it is, or -1
 * @param book      the title of a book, which the original kept in the item's data
 * @param material  for items of a material: its name
 * @param form      for items of a material: the name of the form, such as "ingot"
 */
public record OldStack(String item, int damage, int count, int slot, int key, @Nullable String book, @Nullable String form, @Nullable String material) {
    private static final String MATERIAL_ITEMS = "gregtech:gt.meta.";

    public static OldStack of(String item, int damage, int count) {
        return new OldStack(item, damage, count, -1, -1, null, null, null);
    }

    /** Like the original's {@code OP.form.mat(material, count)}. It gives the ingots of vanilla where they are the same. */
    public static OldStack material(String form, String material, int count) {
        if (form.equals("ingot") && material.equals("Iron")) return new OldStack("minecraft:iron_ingot", 0, count, -1, -1, null, form, material);
        if (form.equals("ingot") && material.equals("Gold")) return new OldStack("minecraft:gold_ingot", 0, count, -1, -1, null, form, material);
        return new OldStack(MATERIAL_ITEMS + form, MaterialCatalog.get().material(material).id(), count, -1, -1, null, form, material);
    }

    public static OldStack book(String item, int damage, String title) {
        return new OldStack(item, damage, 1, -1, -1, title, null, null);
    }

    public OldStack withCount(int count) {
        return new OldStack(item, damage, count, slot, key, book, form, material);
    }

    public OldStack inSlot(int slot) {
        return new OldStack(item, damage, count, slot, key, book, form, material);
    }

    public OldStack asKey(int key) {
        return new OldStack(item, damage, count, slot, key, book, form, material);
    }

    /** As the export writes it. */
    public String describe() {
        return "stack " + item + "/" + damage + "*" + count + (key >= 0 ? " key" + key : "");
    }
}
