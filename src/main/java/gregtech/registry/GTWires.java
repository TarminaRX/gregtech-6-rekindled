package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.pipe.ConnectorItem;
import gregtech.wire.WireBlock;
import gregtech.wire.WireBlockEntity;
import gregtech.wire.WireType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Registers a block for every electric wire and cable in the exported data: 16 sizes of wire of each material, and 5 of
 * cable of those that need insulation.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTWires {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<WireType, DeferredBlock<WireBlock>> WIRES = registerWires();
    private static final Map<MaterialForm, Map<Material, DeferredBlock<WireBlock>>> BY_FORM = groupByForm();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WireBlockEntity>> WIRE_ENTITY =
            BLOCK_ENTITIES.register("wire", () -> BlockEntityType.Builder
                    .of(WireBlockEntity::new, wires().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        TABS.register("electric_wires", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.electric_wires"))
                .icon(() -> wires().filter(GTWires::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> wires()
                        .filter(wire -> !wire.get().type().material().hidden()).forEach(output::accept))
                .build());
    }

    private GTWires() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTWires::registerCapabilities);
    }

    /** All of them, in the original order. */
    public static Stream<DeferredBlock<WireBlock>> wires() {
        return WIRES.values().stream();
    }

    /** All of them by form, such as {@code wireGt01}. */
    public static Map<MaterialForm, Map<Material, DeferredBlock<WireBlock>>> byForm() {
        return BY_FORM;
    }

    public static Optional<DeferredBlock<WireBlock>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    private static Map<WireType, DeferredBlock<WireBlock>> registerWires() {
        Map<WireType, DeferredBlock<WireBlock>> wires = new LinkedHashMap<>();
        MachineDefinitions.ofClass("MultiTileEntityWireElectric", definition -> true).forEach(definition -> {
            WireType type = WireType.of(definition);
            DeferredBlock<WireBlock> block = BLOCKS.register(type.path(), () -> new WireBlock(type));
            ITEMS.register(type.path(), () -> new ConnectorItem(block.get(), type.form(), type.material(), definition.stackSize()));
            wires.put(type, block);
        });
        return Collections.unmodifiableMap(wires);
    }

    private static Map<MaterialForm, Map<Material, DeferredBlock<WireBlock>>> groupByForm() {
        Map<MaterialForm, Map<Material, DeferredBlock<WireBlock>>> byForm = new LinkedHashMap<>();
        WIRES.forEach((type, block) -> byForm
                .computeIfAbsent(type.form(), form -> new LinkedHashMap<>()).put(type.material(), block));
        return Collections.unmodifiableMap(byForm);
    }

    private static boolean isTabIcon(DeferredBlock<WireBlock> wire) {
        return wire.get().type().definition().id() == wire.get().type().definition().creativeTab();
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, WIRE_ENTITY.get(), WireBlockEntity::energyReceiver);
    }
}
