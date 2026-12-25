package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.tank.small.NozzleBlock;
import gregtech.machine.tank.small.NozzleItem;
import gregtech.machine.tank.small.SmallContainerBlock;
import gregtech.machine.tank.small.SmallContainerBlockEntity;
import gregtech.machine.tank.small.SmallContainerItem;
import gregtech.machine.tank.small.SmallContainerKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registers cups, jugs, thermos cans and gas cylinders, and the nozzles for gas.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTSmallTanks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    private static final List<DeferredBlock<SmallContainerBlock>> CONTAINERS = new ArrayList<>();
    private static final List<DeferredBlock<NozzleBlock>> NOZZLES = new ArrayList<>();
    private static final Map<Integer, DeferredBlock<?>> BY_ID = new LinkedHashMap<>();

    static {
        for (SmallContainerKind kind : SmallContainerKind.values()) {
            MachineDefinitions.ofClass(kind.originalClass(), machine -> true).forEach(machine -> {
                String path = pathOf(kind, machine);
                DeferredBlock<SmallContainerBlock> container = BLOCKS.register(path, () -> new SmallContainerBlock(kind, machine));
                ITEMS.<Item>register(path, () -> new SmallContainerItem(container.get()));
                CONTAINERS.add(container);
                BY_ID.put(machine.id(), container);
            });
        }
        registerNozzles("MultiTileEntityFluidNozzle", "nozzle/", " Nozzle", false);
        registerNozzles("MultiTileEntityFluidCapNozzle", "cap_nozzle/", " Cap Nozzle", true);
    }

    public static final DeferredItem<Item> CLAY_CUP = ITEMS.registerSimpleItem("clay_cup");
    public static final DeferredItem<Item> CLAY_JUG = ITEMS.registerSimpleItem("clay_jug");
    /** What a furnace makes them of, by the numbers of the original's small things. */
    private static final Map<Integer, DeferredItem<Item>> CLAY = Map.of(899, CLAY_CUP, 996, CLAY_JUG);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmallContainerBlockEntity>> CONTAINER_ENTITY = BLOCK_ENTITIES.register(
            "small_container", () -> BlockEntityType.Builder.of(SmallContainerBlockEntity::new,
                    CONTAINERS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private GTSmallTanks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(GTSmallTanks::registerCapabilities);
        modBus.addListener(GTSmallTanks::addToCreativeTab);
    }

    public static List<DeferredBlock<SmallContainerBlock>> containers() {
        return Collections.unmodifiableList(CONTAINERS);
    }

    /** Cap nozzles as well. */
    public static List<DeferredBlock<NozzleBlock>> nozzles() {
        return Collections.unmodifiableList(NOZZLES);
    }

    /** All blocks by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    public static Map<Integer, DeferredItem<Item>> clayPartsById() {
        return CLAY;
    }

    private static void registerNozzles(String originalClass, String folder, String suffix, boolean isCap) {
        MachineDefinitions.ofClass(originalClass, machine -> true).forEach(machine -> {
            String path = folder + snakeCase(machine.displayName().replace(suffix, ""));
            DeferredBlock<NozzleBlock> nozzle = BLOCKS.register(path, () -> new NozzleBlock(machine, isCap));
            ITEMS.<Item>register(path, () -> new NozzleItem(nozzle.get()));
            NOZZLES.add(nozzle);
            BY_ID.put(machine.id(), nozzle);
        });
    }

    private static String pathOf(SmallContainerKind kind, MachineDefinition machine) {
        String name = machine.displayName();
        return switch (kind) {
            case CUP -> "cup/" + snakeCase(name.replace(" Cup", ""));
            case JUG -> "jug/" + snakeCase(name.replace(" Jug", ""));
            // The one of aluminium does not say so.
            case THERMOS -> "thermos_can/" + (name.equals("Thermos Can") ? "aluminium" : snakeCase(name.replace(" Thermos Can", "")));
            case GAS_CYLINDER -> "gas_cylinder/" + snakeCase(name.replace(" Barometer Gas Cylinder", ""));
        };
    }

    private static String snakeCase(String name) {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        CONTAINERS.forEach(container -> event.registerItem(
                Capabilities.FluidHandler.ITEM, (stack, context) -> SmallContainerItem.fluidAccess(stack), container));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) {
            CONTAINERS.forEach(event::accept);
            event.accept(CLAY_CUP);
            event.accept(CLAY_JUG);
        }
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) NOZZLES.forEach(event::accept);
    }
}
