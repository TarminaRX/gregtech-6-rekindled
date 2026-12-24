package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The numbers were worked out by hand from {@code Loader_Ores} and {@code PrefixBlock}: level = tool quality (one less
 * when broken), hardness = max(1, base × (1 + level)), resistance = base × (1 + level), or 0 for explosive materials.
 */
class OreBlockTypeTest {

    @ParameterizedTest
    @CsvSource({
            // path,                  material,   level, hardness, resistance
            "ore/stone,               Coal,       0,     1.0,      1.0",
            "ore/stone,               Iron,       2,     3.0,      3.0",
            "ore/stone,               Diamond,    3,     4.0,      4.0",
            "ore/stone,               Iridium,    4,     5.0,      5.0",
            "ore/stone,               Adamantium, 5,     6.0,      6.0",
            "ore/stone,               Vibranium,  15,    16.0,     16.0",
            "ore/stone,               Phosphorus, 0,     1.0,      0.0",
            "broken_ore/stone,        Coal,       0,     1.0,      0.5",
            "broken_ore/stone,        Iron,       1,     1.0,      1.0",
            "broken_ore/stone,        Vibranium,  14,    7.5,      7.5",
            "ore/sandstone,           Iron,       2,     1.8,      2.4",
            "broken_ore/sandstone,    Diamond,    2,     1.0,      1.2",
            "ore/netherrack,          Iron,       2,     1.5,      1.5",
            "broken_ore/netherrack,   Iridium,    3,     1.0,      0.8",
            "ore/end_stone,           Iron,       2,     3.0,      6.0",
            "broken_ore/end_stone,    Iridium,    3,     2.0,      4.0",
            "ore/gravel,              Iron,       2,     1.8,      2.4",
            "ore/sand,                Diamond,    3,     1.6,      2.4",
            "ore/red_sand,            Coal,       0,     1.0,      0.6",
    })
    void followsTheOriginalFormulas(String path, String materialName, int level, float hardness, float resistance) {
        OreBlockType type = OreBlockTypes.all().stream()
                .filter(candidate -> candidate.path().equals(path)).findFirst().orElseThrow();
        Material material = MaterialCatalog.get().material(materialName);
        assertAll(
                () -> assertEquals(level, type.toolLevel(material)),
                () -> assertEquals(hardness, type.hardness(material), 1e-5F),
                () -> assertEquals(resistance, type.explosionResistance(material), 1e-5F));
    }
}
