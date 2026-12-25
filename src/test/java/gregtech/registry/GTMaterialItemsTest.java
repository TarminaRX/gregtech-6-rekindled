package gregtech.registry;

import gregtech.food.FoodBarItem;
import gregtech.item.MaterialItem;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs on a real Minecraft server with the mod loaded. */
@ExtendWith(EphemeralTestServerProvider.class)
class GTMaterialItemsTest {
    private final MaterialCatalog catalog = MaterialCatalog.get();

    @Test
    void registersEveryItemOfTheOriginal(MinecraftServer server) {
        long expected = catalog.forms().stream()
                .filter(MaterialForm::hasItem)
                .mapToLong(form -> catalog.materialsWithItem(form).count())
                .sum();
        // Bars of food are ingots that were food in the original.
        long registered = BuiltInRegistries.ITEM.stream().filter(MaterialItem.class::isInstance).filter(item -> !(item instanceof FoodBarItem)).count();
        assertTrue(expected > 0);
        assertEquals(expected, registered);
    }

    @Test
    void stackSizesFollowTheForm(MinecraftServer server) {
        GTMaterialItems.all().forEach((form, items) -> items.values().forEach(item ->
                assertEquals(form.stackSize(), item.toStack().getMaxStackSize(), item.getId().toString())));
    }

    @Test
    void itemsAreInTheirCommonTags(MinecraftServer server) {
        ItemStack bronzePlate = GTMaterialItems
                .find(catalog.form("plate"), catalog.material("Bronze")).orElseThrow().toStack();
        assertTrue(bronzePlate.is(commonTag("plates/bronze")));
        assertTrue(bronzePlate.is(commonTag("plates")));
        assertTrue(new ItemStack(Items.IRON_INGOT).is(commonTag("ingots/iron")));
    }

    private static TagKey<Item> commonTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
