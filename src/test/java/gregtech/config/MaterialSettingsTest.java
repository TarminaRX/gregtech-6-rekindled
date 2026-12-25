package gregtech.config;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Each setting of a material and a form with a value other than its default. */
@ExtendWith(EphemeralTestServerProvider.class)
class MaterialSettingsTest {
    private final MaterialSettings settings = MaterialSettings.get();

    @Test
    void theDefaultsChangeNothing(MinecraftServer server) {
        for (Material material : MaterialCatalog.get().materials()) assertSame(material, settings.apply(material), material.name());
        List<MaterialForm> forms = List.copyOf(MaterialCatalog.get().forms());
        List<MaterialForm> applied = MaterialSettings.applyToForms(forms);
        for (int i = 0; i < forms.size(); i++) assertSame(forms.get(i), applied.get(i), forms.get(i).name());
    }

    @Test
    void oresGiveMore(MinecraftServer server) {
        Material copper = MaterialCatalog.get().material("Copper");
        try (Setting.Restore ore = settings.<Integer>setting("Copper", "MultiplierOre").set(3);
             Setting.Restore processing = settings.<Integer>setting("oreprocessingoutputmultiplier", "Copper").set(2)) {
            Material changed = settings.apply(copper);
            assertEquals(3, changed.oreMultiplier());
            assertEquals(2, changed.oreProcessingMultiplier());
            assertEquals(copper.meltingPoint(), changed.meltingPoint());
        }
    }

    @Test
    void toolsChange(MinecraftServer server) {
        Material bronze = MaterialCatalog.get().material("Bronze");
        try (Setting.Restore quality = settings.<Integer>setting("Bronze", "ToolQuality").set(5);
             Setting.Restore speed = settings.<Double>setting("Bronze", "ToolSpeed").set(12.5);
             Setting.Restore durability = settings.<Integer>setting("Bronze", "ToolDurability").set(77);
             Setting.Restore handle = settings.<String>setting("Bronze", "ToolHandle").set("Steel")) {
            Material changed = settings.apply(bronze);
            assertEquals(List.of(5, 12.5F, 77L, "Steel"),
                    List.of(changed.toolQuality(), changed.toolSpeed(), changed.toolDurability(), changed.handleMaterial()));
        }
        // Materials without tools have no settings for them, as in the original.
        assertNull(settings.setting("Water", "ToolSpeed"));
    }

    @Test
    void formsStackDifferently(MinecraftServer server) {
        MaterialForm rock = MaterialCatalog.get().form("rockGt");
        MaterialForm ingot = MaterialCatalog.get().form("ingot");
        try (Setting.Restore rocks = settings.<Integer>setting("stacksizes", "rockGt").set(8);
             Setting.Restore ingots = settings.<Integer>setting("stacksizes", "ingot").set(16)) {
            assertEquals(8, MaterialSettings.applyToForms(List.of(rock)).getFirst().stackSize());
            // As in the original, never below the smallest stack a form allows.
            assertEquals(64, MaterialSettings.applyToForms(List.of(ingot)).getFirst().stackSize());
        }
    }
}
