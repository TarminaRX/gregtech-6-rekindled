package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.recipe.exported.OldItems;
import gregtech.recipe.exported.OldRecipe.OldStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** Finds the items of the port that stand for an item in the exported recipes. */
final class OriginalItems {
    private OriginalItems() {}

    /** All items that an old one became, or none if the port does not have it yet. */
    static List<Item> itemsFor(JsonObject old) {
        return OldItems.find(new OldStack(old.get("item").getAsString(), old.get("meta").getAsInt(),
                old.has("prefix") ? old.get("prefix").getAsString() : null,
                old.has("material") ? old.get("material").getAsString() : null, old.get("count").getAsInt()));
    }

    static Optional<ItemStack> stackFor(JsonObject old) {
        return itemsFor(old).stream().findFirst().map(item -> new ItemStack(item, old.get("count").getAsInt()));
    }
}
