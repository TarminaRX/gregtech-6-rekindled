package gregtech.resource;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MaterialAssetsTest {

    @Test
    void everyMaterialItemHasBothTextures() {
        MaterialCatalog catalog = MaterialCatalog.get();
        Set<String> missing = new TreeSet<>();
        for (MaterialForm form : catalog.forms()) {
            if (!form.hasItem()) continue;
            catalog.materialsWithItem(form)
                    .flatMap(material -> texturesOf(form, material))
                    .filter(texture -> MaterialAssets.class.getResource(texture) == null)
                    .forEach(missing::add);
        }
        assertEquals(List.of(), List.copyOf(missing));
    }

    private static Stream<String> texturesOf(MaterialForm form, Material material) {
        String path = "/assets/gregtech/textures/item/" + MaterialAssets.texturePath(form, material);
        return Stream.of(path + ".png", path + "_overlay.png");
    }
}
