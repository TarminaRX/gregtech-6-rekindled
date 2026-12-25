package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.computer.DataSwitchBlock;
import gregtech.machine.computer.DataSwitchBlockEntity;
import gregtech.machine.computer.DataSwitchMenu;
import gregtech.machine.computer.UsbDrive;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Registers the switches for USB sticks and hard drives. The identifiers end up in saved worlds. Changing them breaks those worlds. */
public final class GTComputers {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    public static final DeferredBlock<DataSwitchBlock> USB_SWITCH = registerSwitch("usb_switch", DataSwitchBlock.Kind.USB, "MultiTileEntityUSBSwitch");
    public static final DeferredBlock<DataSwitchBlock> HDD_SWITCH = registerSwitch("hdd_switch", DataSwitchBlock.Kind.HDD, "MultiTileEntityHDDSwitch");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DataSwitchBlockEntity>> DATA_SWITCH_ENTITY = BLOCK_ENTITIES.register("data_switch",
            () -> BlockEntityType.Builder.of(DataSwitchBlockEntity::new, USB_SWITCH.get(), HDD_SWITCH.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<DataSwitchMenu>> DATA_SWITCH_MENU =
            MENUS.register("data_switch", () -> IMenuTypeExtension.create(DataSwitchMenu::onClient));
    /** What is on a USB hard drive. Sticks have {@link GTDataComponents#USB_DATA}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UsbDrive>> USB_DRIVE = COMPONENTS.registerComponentType("usb_drive",
            builder -> builder.persistent(UsbDrive.CODEC).networkSynchronized(UsbDrive.STREAM_CODEC));

    static {
        TABS.register("computing", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech.computing"))
                .icon(USB_SWITCH::toStack).displayItems((parameters, output) -> switches().forEach(output::accept)).build());
    }

    private GTComputers() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTComputers::registerCapabilities);
    }

    public static List<DeferredBlock<DataSwitchBlock>> switches() {
        return List.of(USB_SWITCH, HDD_SWITCH);
    }

    private static DeferredBlock<DataSwitchBlock> registerSwitch(String path, DataSwitchBlock.Kind kind, String originalClass) {
        MachineDefinition definition = MachineDefinitions.ofClass(originalClass, port -> true).getFirst();
        DeferredBlock<DataSwitchBlock> block = BLOCKS.register(path, () -> new DataSwitchBlock(kind, definition));
        ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(definition.stackSize())));
        return block;
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DATA_SWITCH_ENTITY.get(), DataSwitchBlockEntity::automationAccess);
    }
}
