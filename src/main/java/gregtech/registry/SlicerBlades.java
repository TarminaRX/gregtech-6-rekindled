package gregtech.registry;

import gregtech.registry.GTTechnology.Entry;

import java.util.List;

/** What decides how a slicer cuts. The numbers start at 10900. */
final class SlicerBlades {
    static final List<Entry> ENTRIES = List.of(
            item(10900, "slicer_blades/empty", "Slicer Blade Frame"),
            item(10901, "slicer_blades/flat", "Slicer Blades (Flat)"),
            item(10902, "slicer_blades/grid", "Slicer Blades (Grid)"),
            item(10903, "slicer_blades/eighths", "Slicer Blades (Eigths)"),
            item(10904, "slicer_blades/hollow_eighths", "Slicer Blades (Hollow Eigths)"),
            item(10905, "slicer_blades/split", "Slicer Blades (Split)"),
            item(10906, "slicer_blades/quarters", "Slicer Blades (Quarters)"),
            item(10907, "slicer_blades/hollow_quarters", "Slicer Blades (Hollow Quarters)"));

    private SlicerBlades() {}

    private static Entry item(int id, String path, String name) {
        return new Entry(id, path, name, "", false);
    }
}
