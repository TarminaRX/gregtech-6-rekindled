package gregtech.worldgen.dungeon;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTBooks;
import gregtech.registry.GTStorage;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Items of today for those that the original's dungeons contain. */
final class DungeonStacks {
    /** What has been reported missing, so that each comes up once. */
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();

    private DungeonStacks() {}

    /**
     * @return an empty stack if this mod does not have it yet. Counts may be higher than a stack can hold, for mass storage
     */
    static ItemStack of(OldStack old, Dungeon dungeon) {
        ItemStack stack = find(old);
        if (stack.isEmpty()) {
            if (MISSING.add(old.item() + "/" + old.damage() + (old.book() == null ? "" : " " + old.book()))) {
                GregTech.LOGGER.warn("Dungeons need the item {} with damage value {}{}, which does not exist yet", old.item(), old.damage(),
                        old.book() == null ? "" : " (" + old.book() + ")");
            }
            return ItemStack.EMPTY;
        }
        if (old.key() >= 0) {
            stack.set(GTStorage.KEY_NUMBER.get(), dungeon.keyNumbers()[old.key()]);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Key #" + (old.key() + 1)));
        }
        return stack;
    }

    /** What dungeons lack because it does not exist. */
    static Set<String> missing() {
        return Set.copyOf(MISSING);
    }

    private static ItemStack find(OldStack old) {
        if (old.book() != null) return GTBooks.manual(old.book(), old.damage()).copyWithCount(old.count());
        if (old.item().equals(DungeonItems.TOOLS) && old.damage() == DungeonItems.HARD_HAMMER) {
            return GTTools.HARD_HAMMER.get().create(ToolMaterials.of("VanadiumSteel", "Spruce"));
        }
        if (old.form() != null && !old.item().startsWith("minecraft:")) {
            ItemStack stack = MaterialItemLookup.stack(old.form(), MaterialCatalog.get().material(old.material()), 1);
            return stack.isEmpty() ? stack : stack.copyWithCount(old.count());
        }
        for (Item item : OldItems.find(old.item(), old.damage())) return new ItemStack(item, old.count());
        return ItemStack.EMPTY;
    }
}
