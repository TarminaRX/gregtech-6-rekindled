package gregtech.registry;

import gregtech.registry.GTTechnology.Entry;

import java.util.List;

import static gregtech.registry.GTTechnology.item;

/**
 * Motors, pumps, pistons and the like, one of each for every voltage. The numbers start at 12000, with 20 for each kind.
 *
 * <p>In the original, pumps, conveyors and robot arms are covers as well. Covers do not exist yet.
 */
final class ElectricComponents {
    static final List<Entry> ENTRIES = List.of(
            item(12000, "component/motor/ulv", "Compact Electric Motor (ULV)", ""),
            item(12001, "component/motor/lv", "Compact Electric Motor (LV)", ""),
            item(12002, "component/motor/mv", "Compact Electric Motor (MV)", ""),
            item(12003, "component/motor/hv", "Compact Electric Motor (HV)", ""),
            item(12004, "component/motor/ev", "Compact Electric Motor (EV)", ""),
            item(12005, "component/motor/iv", "Compact Electric Motor (IV)", ""),
            item(12006, "component/motor/luv", "Compact Electric Motor (LuV)", ""),
            item(12007, "component/motor/zpm", "Compact Electric Motor (ZPM)", ""),
            item(12008, "component/motor/uv", "Compact Electric Motor (UV)", ""),
            item(12009, "component/motor/puv1", "Compact Electric Motor (PUV1)", ""),
            item(12020, "component/pump/ulv", "Compact Electric Pump (ULV)", ""),
            item(12021, "component/pump/lv", "Compact Electric Pump (LV)", ""),
            item(12022, "component/pump/mv", "Compact Electric Pump (MV)", ""),
            item(12023, "component/pump/hv", "Compact Electric Pump (HV)", ""),
            item(12024, "component/pump/ev", "Compact Electric Pump (EV)", ""),
            item(12025, "component/pump/iv", "Compact Electric Pump (IV)", ""),
            item(12026, "component/pump/luv", "Compact Electric Pump (LuV)", ""),
            item(12027, "component/pump/zpm", "Compact Electric Pump (ZPM)", ""),
            item(12028, "component/pump/uv", "Compact Electric Pump (UV)", ""),
            item(12029, "component/pump/puv1", "Compact Electric Pump (PUV1)", ""),
            item(12040, "component/conveyor/ulv", "Compact Electric Conveyor (ULV)", ""),
            item(12041, "component/conveyor/lv", "Compact Electric Conveyor (LV)", ""),
            item(12042, "component/conveyor/mv", "Compact Electric Conveyor (MV)", ""),
            item(12043, "component/conveyor/hv", "Compact Electric Conveyor (HV)", ""),
            item(12044, "component/conveyor/ev", "Compact Electric Conveyor (EV)", ""),
            item(12045, "component/conveyor/iv", "Compact Electric Conveyor (IV)", ""),
            item(12046, "component/conveyor/luv", "Compact Electric Conveyor (LuV)", ""),
            item(12047, "component/conveyor/zpm", "Compact Electric Conveyor (ZPM)", ""),
            item(12048, "component/conveyor/uv", "Compact Electric Conveyor (UV)", ""),
            item(12049, "component/conveyor/puv1", "Compact Electric Conveyor (PUV1)", ""),
            item(12060, "component/piston/ulv", "Compact Electric Piston (ULV)", ""),
            item(12061, "component/piston/lv", "Compact Electric Piston (LV)", ""),
            item(12062, "component/piston/mv", "Compact Electric Piston (MV)", ""),
            item(12063, "component/piston/hv", "Compact Electric Piston (HV)", ""),
            item(12064, "component/piston/ev", "Compact Electric Piston (EV)", ""),
            item(12065, "component/piston/iv", "Compact Electric Piston (IV)", ""),
            item(12066, "component/piston/luv", "Compact Electric Piston (LuV)", ""),
            item(12067, "component/piston/zpm", "Compact Electric Piston (ZPM)", ""),
            item(12068, "component/piston/uv", "Compact Electric Piston (UV)", ""),
            item(12069, "component/piston/puv1", "Compact Electric Piston (PUV1)", ""),
            item(12080, "component/robot_arm/ulv", "Compact Robot Arm (ULV)", ""),
            item(12081, "component/robot_arm/lv", "Compact Robot Arm (LV)", ""),
            item(12082, "component/robot_arm/mv", "Compact Robot Arm (MV)", ""),
            item(12083, "component/robot_arm/hv", "Compact Robot Arm (HV)", ""),
            item(12084, "component/robot_arm/ev", "Compact Robot Arm (EV)", ""),
            item(12085, "component/robot_arm/iv", "Compact Robot Arm (IV)", ""),
            item(12086, "component/robot_arm/luv", "Compact Robot Arm (LuV)", ""),
            item(12087, "component/robot_arm/zpm", "Compact Robot Arm (ZPM)", ""),
            item(12088, "component/robot_arm/uv", "Compact Robot Arm (UV)", ""),
            item(12089, "component/robot_arm/puv1", "Compact Robot Arm (PUV1)", ""),
            item(12100, "component/field_generator/ulv", "Compact Force Field Emitter (ULV)", ""),
            item(12101, "component/field_generator/lv", "Compact Force Field Emitter (LV)", ""),
            item(12102, "component/field_generator/mv", "Compact Force Field Emitter (MV)", ""),
            item(12103, "component/field_generator/hv", "Compact Force Field Emitter (HV)", ""),
            item(12104, "component/field_generator/ev", "Compact Force Field Emitter (EV)", ""),
            item(12105, "component/field_generator/iv", "Compact Force Field Emitter (IV)", ""),
            item(12106, "component/field_generator/luv", "Compact Force Field Emitter (LuV)", ""),
            item(12107, "component/field_generator/zpm", "Compact Force Field Emitter (ZPM)", ""),
            item(12108, "component/field_generator/uv", "Compact Force Field Emitter (UV)", ""),
            item(12109, "component/field_generator/puv1", "Compact Force Field Emitter (PUV1)", ""),
            item(12120, "component/emitter/ulv", "Compact Signal Emitter (ULV)", ""),
            item(12121, "component/emitter/lv", "Compact Signal Emitter (LV)", ""),
            item(12122, "component/emitter/mv", "Compact Signal Emitter (MV)", ""),
            item(12123, "component/emitter/hv", "Compact Signal Emitter (HV)", ""),
            item(12124, "component/emitter/ev", "Compact Signal Emitter (EV)", ""),
            item(12125, "component/emitter/iv", "Compact Signal Emitter (IV)", ""),
            item(12126, "component/emitter/luv", "Compact Signal Emitter (LuV)", ""),
            item(12127, "component/emitter/zpm", "Compact Signal Emitter (ZPM)", ""),
            item(12128, "component/emitter/uv", "Compact Signal Emitter (UV)", ""),
            item(12129, "component/emitter/puv1", "Compact Signal Emitter (PUV1)", ""),
            item(12140, "component/sensor/ulv", "Compact Sensor (ULV)", ""),
            item(12141, "component/sensor/lv", "Compact Sensor (LV)", ""),
            item(12142, "component/sensor/mv", "Compact Sensor (MV)", ""),
            item(12143, "component/sensor/hv", "Compact Sensor (HV)", ""),
            item(12144, "component/sensor/ev", "Compact Sensor (EV)", ""),
            item(12145, "component/sensor/iv", "Compact Sensor (IV)", ""),
            item(12146, "component/sensor/luv", "Compact Sensor (LuV)", ""),
            item(12147, "component/sensor/zpm", "Compact Sensor (ZPM)", ""),
            item(12148, "component/sensor/uv", "Compact Sensor (UV)", ""),
            item(12149, "component/sensor/puv1", "Compact Sensor (PUV1)", "")
    );

    private ElectricComponents() {}
}
