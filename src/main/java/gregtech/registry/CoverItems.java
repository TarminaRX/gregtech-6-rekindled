package gregtech.registry;

import gregtech.cover.Cover;
import gregtech.cover.CoverPicture;
import gregtech.cover.PanelCover;
import gregtech.cover.VentCover;
import gregtech.registry.GTTechnology.Entry;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static gregtech.registry.GTTechnology.item;

/** Items that are only good as covers, such as the air vent. The numbers start at 1000. */
final class CoverItems {
    static final List<Entry> ENTRIES = List.of(
            item(1000, "cover/blank", "Blank Cover", "*BLANK*"),
            item(1022, "cover/vent", "Air Vent", "Ventilates Air into Tanks and Pipes"));

    private static final int BLANK_DESIGNS = 6;

    private CoverItems() {}

    /** Says what the items of this list do, and those of others that are covers as well. */
    static void addTo(Map<Item, Cover> covers) {
        covers.put(GTTechnology.get(1000).get(), new PanelCover(designs("blank", BLANK_DESIGNS), true, false));
        covers.put(GTTechnology.get(1022).get(), new VentCover());
    }

    /** @param folder below {@code textures/block/cover} */
    private static List<List<CoverPicture>> designs(String folder, int count) {
        return IntStream.range(0, count).mapToObj(number -> List.of(CoverPicture.of(folder + "/" + number))).toList();
    }
}
