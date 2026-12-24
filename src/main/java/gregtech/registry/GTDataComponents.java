package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.machine.rotation.GearSet;
import gregtech.machine.tank.BarrelContents;
import gregtech.tool.ToolMaterials;
import gregtech.item.UsbData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Data that single item stacks carry. The names end up in saved worlds. */
public final class GTDataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ToolMaterials>> TOOL_MATERIALS =
            COMPONENTS.registerComponentType("tool_materials", builder ->
                    builder.persistent(ToolMaterials.CODEC).networkSynchronized(ToolMaterials.STREAM_CODEC));

    /** How worn a tool is, see {@link gregtech.tool.ToolWear}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> TOOL_WEAR = registerNumber("tool_wear");

    /** What is left of an anvil's durability. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> ANVIL_DURABILITY =
            registerNumber("anvil_durability");

    /** Which squares of a mold are carved out, see {@link gregtech.machine.melting.MoldShapes}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MOLD_SHAPE =
            COMPONENTS.registerComponentType("mold_shape", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What is in a barrel, and how it is set up. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BarrelContents>> BARREL_CONTENTS =
            COMPONENTS.registerComponentType("barrel_contents", builder ->
                    builder.persistent(BarrelContents.CODEC).networkSynchronized(BarrelContents.STREAM_CODEC));

    /** What is in a small container, such as a measuring pot. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> STORED_FLUID =
            COMPONENTS.registerComponentType("stored_fluid", builder ->
                    builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    /** How far a measuring pot fills up, if that is less than what fits in. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FILL_LIMIT =
            COMPONENTS.registerComponentType("fill_limit", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What is in a battery, in its own unit. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> STORED_ENERGY = registerNumber("stored_energy");

    /** The gears and the axle in a gearbox. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GearSet>> GEARS =
            COMPONENTS.registerComponentType("gears", builder ->
                    builder.persistent(GearSet.CODEC).networkSynchronized(GearSet.STREAM_CODEC));

    /** What is on a USB stick or drive, see {@link gregtech.item.UsbData}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UsbData>> USB_DATA =
            COMPONENTS.register("usb_data", () -> DataComponentType.<UsbData>builder()
                    .persistent(UsbData.CODEC).networkSynchronized(UsbData.STREAM_CODEC).build());
    /** What a {@link gregtech.item.FluidDisplayItem} shows. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> DISPLAYED_FLUID =
            COMPONENTS.registerComponentType("displayed_fluid", builder ->
                    builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    private GTDataComponents() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    private static DeferredHolder<DataComponentType<?>, DataComponentType<Long>> registerNumber(String name) {
        return COMPONENTS.registerComponentType(name, builder ->
                builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    }
}
