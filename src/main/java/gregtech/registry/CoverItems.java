package gregtech.registry;

import gregtech.cover.Adjustable;
import gregtech.cover.ConveyorCover;
import gregtech.cover.Cover;
import gregtech.cover.CoverControllerCover;
import gregtech.cover.CoverPicture;
import gregtech.cover.DrainCover;
import gregtech.cover.EmitterCover;
import gregtech.cover.FluidFilterCover;
import gregtech.cover.ItemFilterCover;
import gregtech.cover.MachineSwitchCover;
import gregtech.cover.MachineSwitchCover.Kind;
import gregtech.cover.PanelCover;
import gregtech.cover.PumpCover;
import gregtech.cover.RobotArmCover;
import gregtech.cover.SelectorTagCover;
import gregtech.cover.ShutterCover;
import gregtech.cover.VentCover;
import gregtech.cover.WorkbenchCover;
import gregtech.registry.GTTechnology.Entry;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import static gregtech.registry.GTTechnology.item;

/** Items that are only good as covers, such as the air vent. The numbers start at 1000. */
final class CoverItems {
    static final List<Entry> ENTRIES = List.of(
            item(1000, "cover/blank", "Blank Cover", "*BLANK*"),
            item(1001, "cover/crafting", "Crafting Table Cover", "A regular old Workbench as a Cover"),
            item(1003, "cover/auto_switch", "Automatic Machine Switch", "Automatically turns Machines ON/OFF when needed"),
            item(1005, "cover/redstone_switch", "Redstone Machine Switch", "Turns Machines ON/OFF using Redstone"),
            item(1006, "cover/auto_redstone_switch", "Auto Redstone Machine Switch", "Turns ON/OFF using Redstone but lets it finish"),
            item(1020, "cover/drain", "Drain", ""),
            item(1021, "cover/redstone_emitter", "Redstone Emitter", "Emits a constant Redstone Signal"),
            item(1022, "cover/vent", "Air Vent", "Ventilates Air into Tanks and Pipes"),
            item(1023, "cover/item_filter", "Item Filter", "Filters for an Item"),
            item(1024, "cover/fluid_filter", "Fluid Filter", "Filters for a Fluid"),
            item(1025, "cover/cover_controller", "Cover Controller", "Turns Redstone into ON/OFF State for Covers"),
            item(1026, "cover/shutter", "Shutter Cover", "Connects and Disconnects Pipes and Wires"));

    private static final int DESIGNS = 6;
    private static final int FIRST_PUMP = 12020;
    private static final int FIRST_CONVEYOR = 12040;
    private static final int FIRST_ROBOT_ARM = 12080;
    private static final int TIERS = 10;

    private CoverItems() {}

    /** Says what the items of this list do, and those of others that are covers as well. */
    static void addTo(Map<Item, Cover> covers) {
        BiConsumer<Integer, Cover> put = (number, cover) -> covers.put(GTTechnology.get(number).get(), cover);
        put.accept(1000, new PanelCover(designs("blank"), true, false));
        put.accept(1001, new WorkbenchCover(designs("crafting")));
        put.accept(1003, new MachineSwitchCover(Kind.AUTOMATIC));
        put.accept(1005, new MachineSwitchCover(Kind.REDSTONE));
        put.accept(1006, new MachineSwitchCover(Kind.REDSTONE_AND_FINISH));
        put.accept(1020, new DrainCover());
        put.accept(1021, new EmitterCover());
        put.accept(1022, new VentCover());
        put.accept(1023, new ItemFilterCover());
        put.accept(1024, new FluidFilterCover());
        put.accept(1025, new CoverControllerCover());
        put.accept(1026, new ShutterCover());
        for (int tier = 0; tier < TIERS; tier++) {
            put.accept(FIRST_PUMP + tier, new PumpCover(tier));
            put.accept(FIRST_CONVEYOR + tier, new ConveyorCover(tier));
            put.accept(FIRST_ROBOT_ARM + tier, new RobotArmCover(tier));
        }
        for (int number = 0; number <= Adjustable.HIGHEST; number++) {
            covers.put(GTSelectorTags.all().get(number).get(), new SelectorTagCover(number));
        }
    }

    /** @param folder below {@code textures/block/cover} */
    private static List<List<CoverPicture>> designs(String folder) {
        return IntStream.range(0, DESIGNS).mapToObj(number -> List.of(CoverPicture.of(folder + "/" + number))).toList();
    }
}
