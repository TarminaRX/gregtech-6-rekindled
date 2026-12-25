package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinitions;
import gregtech.wire.laser.LaserWireBlock;
import gregtech.wire.laser.LaserWireBlockEntity;
import gregtech.wire.laser.LaserWireItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the only wire for light. Its identifier ends up in saved worlds. */
public final class GTLaserWire {
    private static final String PATH = "laser_fiber_wire";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    public static final DeferredBlock<LaserWireBlock> WIRE = BLOCKS.register(PATH,
            () -> new LaserWireBlock(MachineDefinitions.ofClass("MultiTileEntityWireLaser", definition -> true).getFirst()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaserWireBlockEntity>> WIRE_ENTITY =
            BLOCK_ENTITIES.register(PATH, () -> BlockEntityType.Builder.of(LaserWireBlockEntity::new, WIRE.get()).build(null));

    static {
        ITEMS.register(PATH, () -> new LaserWireItem(WIRE.get()));
        TABS.register("laser_wires", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech.laser_wires"))
                .icon(WIRE::toStack).displayItems((parameters, output) -> output.accept(WIRE)).build());
    }

    private GTLaserWire() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTLaserWire::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, WIRE_ENTITY.get(), LaserWireBlockEntity::energyReceiver);
    }
}
