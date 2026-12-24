package gregtech.material;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResourceNamesTest {

    @ParameterizedTest
    @CsvSource({
            "ingot, ingot",
            "plateDouble, plate_double",
            "WroughtIron, wrought_iron",
            "toolHeadUniversalSpade, tool_head_universal_spade",
            "dustDiv72, dust_div72",
            "GEM_HORIZONTAL, gem_horizontal",
            "PVC, pvc",
    })
    void convertsOriginalNames(String original, String expected) {
        assertEquals(expected, ResourceNames.toSnakeCase(original));
    }
}
