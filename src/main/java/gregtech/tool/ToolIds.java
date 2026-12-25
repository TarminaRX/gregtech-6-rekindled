package gregtech.tool;

import gregtech.registry.GTMoreTools;
import gregtech.tool.electric.ElectricToolItem;
import gregtech.tool.gun.GunItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** The damage value that each tool had in the original, where all tools were one item. Death messages and tooltips are kept by it. */
public final class ToolIds {
    private static final Map<String, Integer> ORDINARY = Map.ofEntries(
            Map.entry("sword", 0), Map.entry("pickaxe", 2), Map.entry("shovel", 4), Map.entry("axe", 6), Map.entry("hoe", 8), Map.entry("saw", 10),
            Map.entry("hard_hammer", 12), Map.entry("soft_hammer", 14), Map.entry("wrench", 16), Map.entry("file", 18), Map.entry("crowbar", 20),
            Map.entry("screwdriver", 22), Map.entry("wire_cutter", 26), Map.entry("branch_cutter", 30), Map.entry("knife", 34),
            Map.entry("plunger", 44), Map.entry("rolling_pin", 46), Map.entry("chisel", 48), Map.entry("monkey_wrench", 52),
            Map.entry("bending_cylinder", 54), Map.entry("magnifying_glass", 62), Map.entry("scissors", 64), Map.entry("pincers", 66),
            Map.entry("hand_drill", 72));

    private ToolIds() {}

    public static OptionalInt of(Item item) {
        if (item instanceof ElectricToolItem electric) return OptionalInt.of(electric.type().originalId());
        if (item instanceof GunItem gun) return OptionalInt.of(gun.type().originalId());
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        Integer ordinary = ORDINARY.get(path);
        if (ordinary != null) return OptionalInt.of(ordinary);
        return GTMoreTools.entries().stream().filter(entry -> entry.item().getId().getPath().equals(path))
                .mapToInt(GTMoreTools.Entry::originalId).findFirst();
    }

    /** The tool with a number of the original, or empty if the port does not have it. */
    public static Optional<Item> itemOf(int originalId) {
        return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof MaterialToolItem && of(item).orElse(-1) == originalId).findFirst();
    }

    /** All tools of the port that the original had. */
    public static Map<String, Integer> ordinary() {
        return ORDINARY;
    }
}
