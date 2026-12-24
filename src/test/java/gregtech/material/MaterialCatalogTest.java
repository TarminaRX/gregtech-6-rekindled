package gregtech.material;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that the exported data arrived complete, using values read by hand from the original source code. */
class MaterialCatalogTest {
    private static final Pattern VALID_PATH = Pattern.compile("[a-z0-9_./-]+");

    private final MaterialCatalog catalog = MaterialCatalog.get();

    @Test
    void bronzeMatchesTheOriginalSource() {
        Material bronze = catalog.material("Bronze");
        assertAll(
                () -> assertEquals(8610, bronze.id()),
                () -> assertEquals(3, bronze.toolTypes()),
                () -> assertEquals(5.5F, bronze.toolSpeed()),
                () -> assertEquals(448, bronze.toolDurability()),
                () -> assertEquals(2, bronze.toolQuality()),
                () -> assertEquals(0xFFD2823C, bronze.colors().opaqueArgb(MatterState.SOLID)));
    }

    @Test
    void plateMatchesTheOriginalSource() {
        MaterialForm plate = catalog.form("plate");
        assertEquals(MaterialUnits.UNIT, plate.amount());
        assertEquals(64, plate.stackSize());
        assertEquals("gregtech:gt.meta.plate", plate.itemId());
    }

    @Test
    void vanillaItemsAreNotDuplicated() {
        MaterialForm ingot = catalog.form("ingot");
        assertFalse(ingot.itemMaterials().contains("Iron"));
        assertFalse(ingot.itemMaterials().contains("Gold"));
        assertTrue(ingot.itemMaterials().contains("Bronze"));
    }

    @Test
    void unlistedProcessingTargetsKeepTheMaterial() {
        Material bronze = catalog.material("Bronze");
        assertNull(bronze.targets().get(ProcessingStep.BENDING));
        assertEquals(new MaterialAmount("Bronze", MaterialUnits.UNIT), bronze.resultOf(ProcessingStep.BENDING));
        assertEquals(0, bronze.resultOf(ProcessingStep.BURNING).amount());
    }

    @Test
    void everyMaterialThatSomethingRefersToExists() {
        for (Material material : catalog.materials()) {
            material.byproducts().forEach(catalog::material);
            material.targets().values().forEach(target -> catalog.material(target.material()));
            if (material.components() != null) {
                material.components().parts().forEach(part -> catalog.material(part.material()));
            }
            if (material.handleMaterial() != null) catalog.material(material.handleMaterial());
            if (material.isReplaced()) catalog.material(material.registersAs());
        }
        for (MaterialForm form : catalog.forms()) {
            form.byproducts().forEach(byproduct -> catalog.material(byproduct.material()));
            form.itemMaterials().forEach(catalog::material);
            form.blockMaterials().forEach(catalog::material);
        }
    }

    @Test
    void resourceNamesAreValidAndDoNotClash() {
        List<Material> withItems = catalog.forms().stream().flatMap(catalog::materialsWithItem).distinct().toList();
        assertUniqueNames(withItems, Material::name);
        assertUniqueNames(catalog.forms().stream().filter(MaterialForm::hasItem).toList(), MaterialForm::name);
    }

    private static <T> void assertUniqueNames(List<T> entries, Function<T, String> nameOf) {
        assertFalse(entries.isEmpty());
        Map<String, String> originalByResourceName = new HashMap<>();
        for (T entry : entries) {
            String original = nameOf.apply(entry);
            String resourceName = ResourceNames.toSnakeCase(original);
            assertTrue(VALID_PATH.matcher(resourceName).matches(), original);
            assertNull(originalByResourceName.put(resourceName, original), "Clash: " + original);
        }
    }
}
