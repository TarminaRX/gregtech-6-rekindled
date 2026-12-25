package gregtech.registry;

import gregtech.cover.Adjustable;
import gregtech.cover.TorchCover;
import gregtech.cover.StatusDisplayCover;
import gregtech.cover.SensorCover;
import gregtech.cover.RedstoneSelectorCover;
import gregtech.cover.RedstoneConductorCover;
import gregtech.cover.RebootSwitchCover;
import gregtech.cover.PressureValveCover;
import gregtech.cover.ManualSelectorCover;
import gregtech.cover.MachineStatus;
import gregtech.cover.ItemRetrieverCover;
import gregtech.cover.EnergyDisplayCover;
import gregtech.cover.CanvasCover;
import gregtech.cover.ButtonPanelCover;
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
import gregtech.cover.WoodPanelCover;
import gregtech.cover.WorkbenchCover;
import gregtech.registry.GTTechnology.Entry;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import static gregtech.registry.GTTechnology.item;

/** Items that are only good as covers, such as the air vent. The numbers start at 1000. */
final class CoverItems {
    private static final int PRESSURE_VALVE = 2000;

    static final List<Entry> ENTRIES = List.of(
            item(1000, "cover/blank", "Blank Cover", "*BLANK*"),
            item(1001, "cover/crafting", "Crafting Table Cover", "A regular old Workbench as a Cover"),
            item(1002, "cover/machine_display", "Machine Status Display Cover", "Shows Machine Status and has ON/OFF Switch"),
            item(1003, "cover/auto_switch", "Automatic Machine Switch", "Automatically turns Machines ON/OFF when needed"),
            item(1004, "cover/energy_display", "Energy Display Cover", "Displays contained Energy"),
            item(1005, "cover/redstone_switch", "Redstone Machine Switch", "Turns Machines ON/OFF using Redstone"),
            item(1006, "cover/auto_redstone_switch", "Auto Redstone Machine Switch", "Turns ON/OFF using Redstone but lets it finish"),
            item(1007, "cover/redstone_selector", "Redstone Selector", "Selector Cover that is controlled by Redstone"),
            item(1008, "cover/manual_selector", "Manual Selector", "Selector Cover that is controlled by Buttons"),
            item(1009, "cover/reboot_switch/1_minute", "Auto Reboot Switch (1 min)", "Attempts to Reboot a Machine every Minute"),
            item(1010, "cover/reboot_switch/5_minutes", "Auto Reboot Switch (5 mins)", "Attempts to Reboot a Machine every 5 Minutes"),
            item(1011, "cover/reboot_switch/10_minutes", "Auto Reboot Switch (10 mins)", "Attempts to Reboot a Machine every 10 Minutes"),
            item(1012, "cover/reboot_switch/20_minutes", "Auto Reboot Switch (20 mins)", "Attempts to Reboot a Machine every 20 Minutes"),
            item(1013, "cover/reboot_switch/30_minutes", "Auto Reboot Switch (30 mins)", "Attempts to Reboot a Machine every 30 Minutes"),
            item(1014, "cover/energy_sensor", "Energy Sensor", "Emits depending on Energy stored"),
            item(1015, "cover/activity_detector/possible", "Activity Detector (Possible)", "Emits when Machine could run"),
            item(1016, "cover/activity_detector/running", "Activity Detector (Running)", "Emits when Machine is running"),
            item(1017, "cover/activity_detector/processing", "Activity Detector (Processing)", "Emits when Machine is processing"),
            item(1018, "cover/progress_sensor", "Progress Sensor", "Emits depending on Progress"),
            item(1019, "cover/activity_detector/success", "Activity Detector (Success)", "Emits when Machine produced something"),
            item(1020, "cover/drain", "Drain", ""),
            item(1021, "cover/redstone_emitter", "Redstone Emitter", "Emits a constant Redstone Signal"),
            item(1022, "cover/vent", "Air Vent", "Ventilates Air into Tanks and Pipes"),
            item(1023, "cover/item_filter", "Item Filter", "Filters for an Item"),
            item(1024, "cover/fluid_filter", "Fluid Filter", "Filters for a Fluid"),
            item(1025, "cover/cover_controller", "Cover Controller", "Turns Redstone into ON/OFF State for Covers"),
            item(1026, "cover/shutter", "Shutter Cover", "Connects and Disconnects Pipes and Wires"),
            item(1027, "cover/button_selector", "Button Panel Selector", "Selector Cover that is controlled by Buttons"),
            item(1028, "cover/warning", "Warning Cover", "Warns about certain Types of Danger"),
            item(1029, "cover/redstone_conductor/accept", "Redstone Conductor Cover (Accept)", "Redstone will transfer to emitting Conductors"),
            item(1030, "cover/redstone_conductor/emit", "Redstone Conductor Cover (Emit)", "Redstone of accepting Conductors gets emitted"),
            item(1031, "cover/item_retriever", "Item Retriever Cover", "Pulls Items from the attached Pipe Network"),
            item(PRESSURE_VALVE, "cover/pressure_valve", "Pressure Valve", ""));

    private static final int DESIGNS = 6;
    private static final int WARNINGS = 20;
    private static final int FIRST_PUMP = 12020;
    private static final int FIRST_CONVEYOR = 12040;
    private static final int FIRST_ROBOT_ARM = 12080;
    private static final int TIERS = 10;
    private static final int[] REBOOT_MINUTES = {1, 5, 10, 20, 30};

    private CoverItems() {}

    /** Says what the items of this list do, and those of others that are covers as well. */
    static void addTo(Map<Item, Cover> covers) {
        BiConsumer<Integer, Cover> put = (number, cover) -> covers.put(GTTechnology.get(number).get(), cover);
        put.accept(1000, new PanelCover(designs("blank", DESIGNS), true, false));
        put.accept(1001, new WorkbenchCover(designs("crafting", DESIGNS)));
        put.accept(1002, new StatusDisplayCover());
        put.accept(1003, new MachineSwitchCover(Kind.AUTOMATIC));
        put.accept(1004, new EnergyDisplayCover());
        put.accept(1005, new MachineSwitchCover(Kind.REDSTONE));
        put.accept(1006, new MachineSwitchCover(Kind.REDSTONE_AND_FINISH));
        put.accept(1007, new RedstoneSelectorCover());
        put.accept(1008, new ManualSelectorCover());
        for (int i = 0; i < REBOOT_MINUTES.length; i++) put.accept(1009 + i, new RebootSwitchCover(REBOOT_MINUTES[i]));
        put.accept(1014, SensorCover.energy());
        put.accept(1015, SensorCover.detector("detectorrunningpossible", 1, MachineStatus::couldWork));
        put.accept(1016, SensorCover.detector("detectorrunningpassively", 2, MachineStatus::hasPower));
        put.accept(1017, SensorCover.detector("detectorrunningactively", 3, MachineStatus::isWorking));
        put.accept(1018, SensorCover.progress());
        put.accept(1019, SensorCover.detector("detectorrunningsuccessfully", 4, MachineStatus::hasSucceeded));
        put.accept(1020, new DrainCover());
        put.accept(1021, new EmitterCover());
        put.accept(1022, new VentCover());
        put.accept(1023, new ItemFilterCover());
        put.accept(1024, new FluidFilterCover());
        put.accept(1025, new CoverControllerCover());
        put.accept(1026, new ShutterCover());
        put.accept(1027, new ButtonPanelCover());
        put.accept(1028, new PanelCover(designs("warning", WARNINGS), true, false));
        put.accept(1029, new RedstoneConductorCover(true));
        put.accept(1030, new RedstoneConductorCover(false));
        put.accept(1031, new ItemRetrieverCover());
        put.accept(PRESSURE_VALVE, new PressureValveCover());
        for (int tier = 0; tier < TIERS; tier++) {
            put.accept(FIRST_PUMP + tier, new PumpCover(tier));
            put.accept(FIRST_CONVEYOR + tier, new ConveyorCover(tier));
            put.accept(FIRST_ROBOT_ARM + tier, new RobotArmCover(tier));
        }
        GTWoods.panels().values().forEach(panel -> covers.put(panel.item().get(), new WoodPanelCover(panel.texture())));
        GTBuildingBlocks.addCoversTo(covers);
        for (int number = 0; number <= Adjustable.HIGHEST; number++) {
            covers.put(GTSelectorTags.all().get(number).get(), new SelectorTagCover(number));
        }
        covers.put(Items.REDSTONE_TORCH, new TorchCover("redstonetorch", true));
        covers.put(Items.REPEATER, new TorchCover("redstonerepeater", false));
        for (DyeColor color : DyeColor.values()) covers.put(GTPaper.canvas(color).asItem(), new CanvasCover(color));
    }

    /** @param folder below {@code textures/block/cover} */
    private static List<List<CoverPicture>> designs(String folder, int count) {
        return IntStream.range(0, count).mapToObj(number -> List.of(CoverPicture.of(folder + "/" + number))).toList();
    }
}
