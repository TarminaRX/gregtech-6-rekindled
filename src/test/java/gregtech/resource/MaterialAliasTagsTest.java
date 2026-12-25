package gregtech.resource;

import gregtech.material.BeaconPayment;
import gregtech.material.Material;
import gregtech.material.MaterialAliases;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Growth;
import gregtech.registry.GTMaterialItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The original's other names for materials, such as "ingotAluminum", are tags as well. */
@ExtendWith(EphemeralTestServerProvider.class)
class MaterialAliasTagsTest {
    @Test
    void itemsHaveTheOtherNamesOfTheirMaterial(MinecraftServer server) {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (MaterialAliases.Alias alias : MaterialAliases.all()) {
            if (catalog.materials().stream().noneMatch(material -> material.name().equals(alias.material()))) continue;
            Material material = catalog.material(alias.material());
            for (MaterialForm form : catalog.forms()) {
                if (!alias.covers(form)) continue;
                var item = GTMaterialItems.find(form, material);
                if (item.isEmpty()) continue;
                TagKey<net.minecraft.world.item.Item> tag = TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(form, alias.alias()));
                if (new ItemStack(item.get().get()).is(tag)) found++;
                else missing.add(item.get().getId() + " in " + tag.location());
            }
        }
        assertEquals(List.of(), missing.stream().limit(20).toList(), missing.size() + " are missing");
        Growth.atLeast(60_329, found, "items with the other names of their material");
        assertTrue(new ItemStack(GTMaterialItems.find(catalog.form("ingot"), catalog.material("Aluminium")).orElseThrow().get())
                .is(TagKey.create(Registries.ITEM, net.minecraft.resources.ResourceLocation.parse("c:ingots/aluminum"))));
    }

    @Test
    void valuableIngotsAndGemsPayBeacons(MinecraftServer server) {
        MaterialCatalog catalog = MaterialCatalog.get();
        GTMaterialItems.all().forEach((form, items) -> items.forEach((material, item) ->
                assertEquals(BeaconPayment.accepts(form, material), new ItemStack(item.get()).is(ItemTags.BEACON_PAYMENT_ITEMS), item.getId().toString())));
        assertTrue(new ItemStack(GTMaterialItems.find(catalog.form("ingot"), catalog.material("Steel")).orElseThrow().get()).is(ItemTags.BEACON_PAYMENT_ITEMS));
    }
}
