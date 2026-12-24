package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.AxleItem;
import gregtech.machine.rotation.AxleSize;
import gregtech.machine.rotation.AxleType;
import gregtech.machine.rotation.CrankBlock;
import gregtech.machine.rotation.CrankBlockEntity;
import gregtech.machine.rotation.GearboxBlock;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.machine.rotation.LastClicks;
import gregtech.machine.rotation.RotationConverterBlockEntity;
import gregtech.machine.rotation.RotationEngineBlock;
import gregtech.machine.rotation.RotationEngineBlockEntity;
import gregtech.machine.rotation.RotationTransformerBlock;
import gregtech.machine.rotation.RotationTransformerBlockEntity;
import gregtech.machine.rotation.SteamTurbineBlock;
import gregtech.machine.rotation.SteamTurbineBlockEntity;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers everything that makes, carries and changes rotation: steam turbines, axles, gearboxes, transformers, rotation
 * engines and the hand crank.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTRotation {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final int GEARBOX_TAB_ICON = 24819;

    private static final List<DeferredBlock<SteamTurbineBlock>> STEAM_TURBINES = registerAll(
            "MultiTileEntityTurbineSteam", machine -> "turbine/steam/" + machine.materialPath(), SteamTurbineBlock::new);
    private static final Map<AxleType, DeferredBlock<AxleBlock>> AXLES = registerAxles();
    private static final List<DeferredBlock<GearboxBlock>> GEARBOXES = registerAll(
            "MultiTileEntityGearBox", machine -> "gearbox/" + materialOf(machine), GearboxBlock::new);
    private static final List<DeferredBlock<RotationTransformerBlock>> TRANSFORMERS = registerAll(
            "MultiTileEntityTransformerRotation", machine -> "transformer/rotation/" + materialOf(machine), RotationTransformerBlock::new);
    private static final List<DeferredBlock<RotationEngineBlock>> ROTATION_ENGINES = registerAll(
            "MultiTileEntityEngineRotation", machine -> "engine/rotation/" + materialOf(machine), RotationEngineBlock::new);
    private static final DeferredBlock<CrankBlock> CRANK =
            registerAll("MultiTileEntityCrank", machine -> "crank", CrankBlock::new).getFirst();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTurbineBlockEntity>> STEAM_TURBINE_ENTITY =
            BLOCK_ENTITIES.register("steam_turbine", () -> BlockEntityType.Builder
                    .of(SteamTurbineBlockEntity::new, toArray(STEAM_TURBINES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AxleBlockEntity>> AXLE_ENTITY =
            BLOCK_ENTITIES.register("axle", () -> BlockEntityType.Builder
                    .of(AxleBlockEntity::new, toArray(List.copyOf(AXLES.values()))).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearboxBlockEntity>> GEARBOX_ENTITY =
            BLOCK_ENTITIES.register("gearbox", () -> BlockEntityType.Builder
                    .of(GearboxBlockEntity::new, toArray(GEARBOXES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotationTransformerBlockEntity>> TRANSFORMER_ENTITY =
            BLOCK_ENTITIES.register("rotation_transformer", () -> BlockEntityType.Builder
                    .of(RotationTransformerBlockEntity::new, toArray(TRANSFORMERS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotationEngineBlockEntity>> ROTATION_ENGINE_ENTITY =
            BLOCK_ENTITIES.register("rotation_engine", () -> BlockEntityType.Builder
                    .of(RotationEngineBlockEntity::new, toArray(ROTATION_ENGINES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrankBlockEntity>> CRANK_ENTITY =
            BLOCK_ENTITIES.register("crank", () -> BlockEntityType.Builder
                    .of(CrankBlockEntity::new, CRANK.get()).build(null));

    static {
        TABS.register("turbines", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.turbines"))
                .icon(() -> STEAM_TURBINES.stream().filter(GTRotation::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> STEAM_TURBINES.forEach(output::accept))
                .build());
        TABS.register("axles_and_gearboxes", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.axles_and_gearboxes"))
                .icon(() -> GEARBOXES.stream().filter(box -> box.get().definition().id() == GEARBOX_TAB_ICON).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> {
                    AXLES.values().forEach(output::accept);
                    ROTATION_ENGINES.forEach(output::accept);
                    TRANSFORMERS.forEach(output::accept);
                    GEARBOXES.forEach(output::accept);
                })
                .build());
    }

    private GTRotation() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTRotation::registerCapabilities);
        modBus.addListener(GTRotation::addToCreativeTab);
        LastClicks.register();
    }

    public static List<DeferredBlock<SteamTurbineBlock>> steamTurbines() {
        return STEAM_TURBINES;
    }

    /** All of them, in the original order. */
    public static Stream<DeferredBlock<AxleBlock>> axles() {
        return AXLES.values().stream();
    }

    public static DeferredBlock<AxleBlock> axle(AxleSize size, Material material) {
        return AXLES.entrySet().stream()
                .filter(axle -> axle.getKey().size() == size && axle.getKey().material() == material)
                .map(Map.Entry::getValue).findFirst().orElseThrow();
    }

    public static List<DeferredBlock<GearboxBlock>> gearboxes() {
        return GEARBOXES;
    }

    public static List<DeferredBlock<RotationTransformerBlock>> transformers() {
        return TRANSFORMERS;
    }

    public static List<DeferredBlock<RotationEngineBlock>> rotationEngines() {
        return ROTATION_ENGINES;
    }

    public static DeferredBlock<CrankBlock> crank() {
        return CRANK;
    }

    /** Everything with a front. */
    public static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.of(STEAM_TURBINES, TRANSFORMERS, ROTATION_ENGINES, List.of(CRANK)).flatMap(List::stream);
    }

    /** All blocks, by the machine of the original that they stand for. */
    public static Map<MachineDefinition, DeferredBlock<?>> all() {
        Map<MachineDefinition, DeferredBlock<?>> all = new LinkedHashMap<>();
        AXLES.forEach((type, block) -> all.put(type.definition(), block));
        GEARBOXES.forEach(block -> all.put(block.get().definition(), block));
        machines().forEach(block -> all.put(block.get().definition(), block));
        return Collections.unmodifiableMap(all);
    }

    private static Map<AxleType, DeferredBlock<AxleBlock>> registerAxles() {
        Map<AxleType, DeferredBlock<AxleBlock>> axles = new LinkedHashMap<>();
        MachineDefinitions.ofClass("MultiTileEntityAxle", machine -> true).forEach(definition -> {
            AxleType type = AxleType.of(definition);
            DeferredBlock<AxleBlock> block = BLOCKS.register(type.path(), () -> new AxleBlock(type));
            ITEMS.register(type.path(), () -> new AxleItem(block.get()));
            axles.put(type, block);
        });
        return Collections.unmodifiableMap(axles);
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            DeferredBlock<T> block = BLOCKS.register(path.apply(machine), () -> factory.apply(machine));
            ITEMS.register(path.apply(machine), () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
            return block;
        }).toList();
    }

    private static String materialOf(MachineDefinition machine) {
        return ResourceNames.toSnakeCase(machine.parameters().getString("gt.material"));
    }

    private static boolean isTabIcon(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().id() == block.get().definition().creativeTab();
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) event.accept(CRANK);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, STEAM_TURBINE_ENTITY.get(), SteamTurbineBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, AXLE_ENTITY.get(), AxleBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, GEARBOX_ENTITY.get(), GearboxBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, TRANSFORMER_ENTITY.get(), RotationConverterBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, ROTATION_ENGINE_ENTITY.get(), RotationConverterBlockEntity::energyReceiver);
    }
}
