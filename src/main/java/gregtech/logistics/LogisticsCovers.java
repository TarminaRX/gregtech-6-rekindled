package gregtech.logistics;

import gregtech.cover.Cover;
import gregtech.logistics.LogisticsBusCover.Kind;
import gregtech.logistics.LogisticsPlan.Use;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;

import java.util.List;
import java.util.function.Supplier;

/** All covers of logistics networks. {@code import_logistics_textures.py} reads the numbers and paths. */
public final class LogisticsCovers {
    /**
     * @param number damage value in the original
     * @param path   below {@code cover/logistics}. It ends up in saved worlds
     */
    public record Entry(int number, String path, String name, Supplier<Cover> cover) {}

    /** In a crafting grid, the displays turn into each other in this order, and so do the others. */
    public static final List<Entry> DISPLAYS = List.of(
            display(1086, "cpu_logic_display", "Logistics Display (CPU Logic)", LogisticsCoreBlockEntity.Kind.LOGIC),
            display(1087, "cpu_control_display", "Logistics Display (CPU Control)", LogisticsCoreBlockEntity.Kind.CONTROL),
            display(1088, "cpu_storage_display", "Logistics Display (CPU Storage)", LogisticsCoreBlockEntity.Kind.STORAGE),
            display(1089, "cpu_conversion_display", "Logistics Display (CPU Conversion)", LogisticsCoreBlockEntity.Kind.CONVERSION));
    public static final List<Entry> BUSES = List.of(
            bus(1090, "fluid_export_bus", "Filtered Logistics Export Bus (Fluid)", Kind.FLUID, Use.EXPORT),
            bus(1091, "fluid_import_bus", "Filtered Logistics Import Bus (Fluid)", Kind.FLUID, Use.IMPORT),
            bus(1092, "fluid_storage_bus", "Filtered Logistics Storage Bus (Fluid)", Kind.FLUID, Use.STORAGE),
            bus(1093, "item_export_bus", "Filtered Logistics Export Bus (Item)", Kind.ITEM, Use.EXPORT),
            bus(1094, "item_import_bus", "Filtered Logistics Import Bus (Item)", Kind.ITEM, Use.IMPORT),
            bus(1095, "item_storage_bus", "Filtered Logistics Storage Bus (Item)", Kind.ITEM, Use.STORAGE),
            bus(1096, "export_bus", "Generic Logistics Export Bus", Kind.GENERIC, Use.EXPORT),
            bus(1097, "import_bus", "Generic Logistics Import Bus", Kind.GENERIC, Use.IMPORT),
            bus(1098, "storage_bus", "Generic Logistics Storage Bus", Kind.GENERIC, Use.STORAGE),
            bus(1099, "dump_bus", "Logistics Dump Bus (Item)", Kind.DUMP, Use.EXPORT));

    private LogisticsCovers() {}

    private static Entry display(int number, String path, String name, LogisticsCoreBlockEntity.Kind kind) {
        return new Entry(number, path, name, () -> new LogisticsDisplayCover(kind));
    }

    private static Entry bus(int number, String path, String name, Kind kind, Use use) {
        return new Entry(number, path, name, () -> new LogisticsBusCover(kind, use));
    }
}
