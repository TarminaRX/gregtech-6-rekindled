package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.BasicMachineMenu;
import gregtech.machine.basic.BasicMachineType;
import gregtech.machine.basic.FurnaceRecipeSource;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.recipe.AutoclaveRecipes;
import gregtech.recipe.AutocrafterRecipes;
import gregtech.recipe.BathRecipes;
import gregtech.recipe.BoxinatorRecipes;
import gregtech.recipe.BumblelyzerRecipes;
import gregtech.recipe.CannerRecipes;
import gregtech.recipe.CentrifugeRecipes;
import gregtech.recipe.ClashingRecipes;
import gregtech.recipe.ClusterMillRecipes;
import gregtech.recipe.CoagulatorRecipes;
import gregtech.recipe.CompressorRecipes;
import gregtech.recipe.CrusherRecipes;
import gregtech.recipe.CryoMixerRecipes;
import gregtech.recipe.CutterRecipes;
import gregtech.recipe.ElectrolyzerRecipes;
import gregtech.recipe.ExtruderRecipes;
import gregtech.recipe.FermenterRecipes;
import gregtech.recipe.FreezerRecipes;
import gregtech.recipe.GenerifierRecipes;
import gregtech.recipe.InjectorRecipes;
import gregtech.recipe.LaserEngraverRecipes;
import gregtech.recipe.LatheRecipes;
import gregtech.recipe.LightningRecipes;
import gregtech.recipe.LoomRecipes;
import gregtech.recipe.MagneticSeparatorRecipes;
import gregtech.recipe.MatterFabricatorRecipes;
import gregtech.recipe.MixerRecipes;
import gregtech.recipe.MolecularScannerRecipes;
import gregtech.recipe.NanoFabricatorRecipes;
import gregtech.recipe.PlantalyzerRecipes;
import gregtech.recipe.PolarizerRecipes;
import gregtech.recipe.PressRecipes;
import gregtech.recipe.PrinterRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeSource;
import gregtech.recipe.ReplicatorRecipes;
import gregtech.recipe.RollBenderRecipes;
import gregtech.recipe.RollFormerRecipes;
import gregtech.recipe.RollingMillRecipes;
import gregtech.recipe.SharpenerRecipes;
import gregtech.recipe.ShredderRecipes;
import gregtech.recipe.SifterRecipes;
import gregtech.recipe.SlicerRecipes;
import gregtech.recipe.SluiceRecipes;
import gregtech.recipe.SmelterRecipes;
import gregtech.recipe.SqueezerRecipes;
import gregtech.recipe.SteamCrackerRecipes;
import gregtech.recipe.UnboxinatorRecipes;
import gregtech.recipe.VisualScannerRecipes;
import gregtech.recipe.WelderRecipes;
import gregtech.recipe.WiremillRecipes;
import gregtech.recipe.exported.ExportedRecipes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Registers machines, one block for every tier in the exported data.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTMachines {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** What ovens do, small and large ones. */
    static final RecipeMap FURNACE = RecipeMap.of("mc.recipe.furnace", List.of(new FurnaceRecipeSource()));

    /** Every kind of basic machine. A new one needs a line here and its textures, see import_machine_textures.py. */
    private static final List<BasicMachineType> BASIC_MACHINE_TYPES = List.of(
            new BasicMachineType("oven", FURNACE),
            new BasicMachineType("crusher", CrusherRecipes.CRUSHER),
            new BasicMachineType("sifter", SifterRecipes.SIFTER),
            new BasicMachineType("squeezer", SqueezerRecipes.SQUEEZER),
            new BasicMachineType("compressor", CompressorRecipes.COMPRESSOR),
            new BasicMachineType("press", PressRecipes.PRESS),
            new BasicMachineType("roaster", ExportedRecipes.map("gt.recipe.roaster")),
            new BasicMachineType("distillery", ExportedRecipes.map("gt.recipe.distillery")),
            new BasicMachineType("extruder", ExtruderRecipes.EXTRUDER),
            new BasicMachineType("smelter", SmelterRecipes.SMELTER),
            new BasicMachineType("crystallisation_crucible", ExportedRecipes.map("gt.recipe.crystallisationcrucible")),
            new BasicMachineType("dryer", ExportedRecipes.map("gt.recipe.drying")),
            new BasicMachineType("laminator", ExportedRecipes.map("gt.recipe.laminator")),
            new BasicMachineType("catalytic_cracker", ExportedRecipes.map("gt.recipe.catalyticcracking")),
            new BasicMachineType("steam_cracker", SteamCrackerRecipes.STEAM_CRACKER),
            new BasicMachineType("fermenter", FermenterRecipes.FERMENTER),
            new BasicMachineType("melter", SmelterRecipes.MELTER),
            new BasicMachineType("lathe", LatheRecipes.LATHE),
            new BasicMachineType("buzzsaw", CutterRecipes.CUTTER),
            new BasicMachineType("rolling_mill", RollingMillRecipes.ROLLING_MILL),
            new BasicMachineType("roll_bender", RollBenderRecipes.ROLL_BENDER),
            new BasicMachineType("roll_former", RollFormerRecipes.ROLL_FORMER),
            new BasicMachineType("cluster_mill", ClusterMillRecipes.CLUSTER_MILL),
            new BasicMachineType("wiremill", WiremillRecipes.WIREMILL),
            new BasicMachineType("sanding_machine", SharpenerRecipes.SHARPENER),
            new BasicMachineType("shredder", ShredderRecipes.SHREDDER),
            new BasicMachineType("centrifuge", CentrifugeRecipes.CENTRIFUGE),
            new BasicMachineType("mixer", MixerRecipes.MIXER),
            new BasicMachineType("burner_mixer",
                    RecipeMap.of("gt.recipe.burnmixer", List.of(new ClashingRecipes(ExportedRecipes.of("gt.recipe.burnmixer"))))),
            new BasicMachineType("pressure_washer", ExportedRecipes.map("gt.recipe.pressurewasher")),
            new BasicMachineType("sluice", SluiceRecipes.SLUICE),
            new BasicMachineType("loom", LoomRecipes.LOOM),
            new BasicMachineType("polarizer", PolarizerRecipes.POLARIZER),
            new BasicMachineType("magnetic_separator", MagneticSeparatorRecipes.MAGNETIC_SEPARATOR),
            new BasicMachineType("bath", BathRecipes.BATH),
            new BasicMachineType("coagulator", CoagulatorRecipes.COAGULATOR),
            new BasicMachineType("autoclave", AutoclaveRecipes.AUTOCLAVE),
            new BasicMachineType("generifier", GenerifierRecipes.GENERIFIER),
            new BasicMachineType("laser_engraver", LaserEngraverRecipes.LASER_ENGRAVER),
            new BasicMachineType("laser_welder", WelderRecipes.WELDER),
            new BasicMachineType("canning_machine", CannerRecipes.CANNER),
            new BasicMachineType("injector", InjectorRecipes.INJECTOR),
            new BasicMachineType("electrolyzer", ElectrolyzerRecipes.ELECTROLYZER),
            new BasicMachineType("electric_mixer", MixerRecipes.MIXER),
            new BasicMachineType("electric_loom", LoomRecipes.LOOM),
            new BasicMachineType("electric_sifter", SifterRecipes.SIFTER),
            new BasicMachineType("boxinator", BoxinatorRecipes.BOXINATOR),
            new BasicMachineType("unboxinator", UnboxinatorRecipes.UNBOXINATOR),
            new BasicMachineType("autocrafter", AutocrafterRecipes.AUTOCRAFTER),
            new BasicMachineType("slicer", SlicerRecipes.SLICER),
            new BasicMachineType("lightning_processor", LightningRecipes.LIGHTNING),
            new BasicMachineType("freezer", FreezerRecipes.FREEZER),
            new BasicMachineType("cryo_mixer", CryoMixerRecipes.CRYO_MIXER),
            new BasicMachineType("nanoscale_fabricator", NanoFabricatorRecipes.NANO_FABRICATOR),
            new BasicMachineType("matter_fabricator", MatterFabricatorRecipes.MATTER_FABRICATOR),
            new BasicMachineType("matter_replicator", ReplicatorRecipes.REPLICATOR),
            new BasicMachineType("molecular_scanner", MolecularScannerRecipes.MOLECULAR_SCANNER),
            new BasicMachineType("printer", PrinterRecipes.PRINTER),
            new BasicMachineType("visual_scanner", VisualScannerRecipes.VISUAL_SCANNER),
            new BasicMachineType("plantalyzer", PlantalyzerRecipes.PLANTALYZER),
            new BasicMachineType("bumblelyzer", BumblelyzerRecipes.BUMBLELYZER));

    private static final List<DeferredBlock<SolidBurningBoxBlock>> SOLID_BURNING_BOXES = registerSolidBurningBoxes();
    private static final List<DeferredBlock<BasicMachineBlock>> BASIC_MACHINES =
            BASIC_MACHINE_TYPES.stream().flatMap(type -> registerBasicMachines(type).stream()).toList();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolidBurningBoxBlockEntity>> SOLID_BURNING_BOX_ENTITY =
            BLOCK_ENTITIES.register("solid_burning_box", () -> BlockEntityType.Builder
                    .of(SolidBurningBoxBlockEntity::new, toArray(SOLID_BURNING_BOXES)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicMachineBlockEntity>> BASIC_MACHINE_ENTITY =
            BLOCK_ENTITIES.register("basic_machine", () -> BlockEntityType.Builder
                    .of(BasicMachineBlockEntity::new, toArray(BASIC_MACHINES)).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<BasicMachineMenu>> BASIC_MACHINE_MENU =
            MENUS.register("basic_machine", () -> IMenuTypeExtension.create(BasicMachineMenu::onClient));

    static {
        registerTab("burning_boxes", SOLID_BURNING_BOXES);
        registerTab("basic_machines", BASIC_MACHINES);
    }

    private GTMachines() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTMachines::registerCapabilities);
        modBus.addListener((FMLCommonSetupEvent event) -> BASIC_MACHINE_TYPES.forEach(type -> type.recipes().prepare()));
    }

    public static List<DeferredBlock<SolidBurningBoxBlock>> solidBurningBoxes() {
        return SOLID_BURNING_BOXES;
    }

    public static List<DeferredBlock<BasicMachineBlock>> basicMachines() {
        return BASIC_MACHINES;
    }

    /** All tiers of one kind, such as {@code oven}. */
    public static List<DeferredBlock<BasicMachineBlock>> basicMachines(String path) {
        return BASIC_MACHINES.stream().filter(block -> block.get().type().path().equals(path)).toList();
    }

    public static Stream<DeferredBlock<? extends MachineBlock>> all() {
        return Stream.concat(SOLID_BURNING_BOXES.stream(), BASIC_MACHINES.stream());
    }

    private static List<DeferredBlock<BasicMachineBlock>> registerBasicMachines(BasicMachineType type) {
        List<DeferredBlock<BasicMachineBlock>> tiers = registerAll(
                definitionsOf(type),
                // Machines with a single tier do not name their material.
                machine -> machine.displayName().endsWith(")") ? type.path() + "/" + machine.materialPath() : type.path(),
                machine -> new BasicMachineBlock(machine, type));
        if (tiers.isEmpty()) throw new IllegalStateException("The export has no machine for " + type.recipes().settings().name());
        return tiers;
    }

    /** Mixers, looms and sifters exist for rotation or strokes, and again for electricity. The names tell them apart. */
    private static List<MachineDefinition> definitionsOf(BasicMachineType type) {
        Predicate<MachineDefinition> doesThem = machine ->
                machine.parameters().getString("gt.recipemap").equals(type.recipes().settings().name());
        List<MachineDefinition> machines = type.path().startsWith("electric_") ? List.of() : MachineDefinitions.matching(machine ->
                machine.originalClass().endsWith(".MultiTileEntityBasicMachine") && doesThem.test(machine));
        return !machines.isEmpty() ? machines : MachineDefinitions.ofClass("MultiTileEntityBasicMachineElectric", doesThem);
    }

    private static List<DeferredBlock<SolidBurningBoxBlock>> registerSolidBurningBoxes() {
        List<DeferredBlock<SolidBurningBoxBlock>> boxes = new ArrayList<>(registerAll(
                MachineDefinitions.ofClass("MultiTileEntityGeneratorBrick", machine -> true),
                machine -> "burning_box/solid/brick",
                SolidBurningBoxBlock::new));
        boxes.addAll(registerAll(
                MachineDefinitions.ofClass("MultiTileEntityGeneratorMetal", machine -> true),
                machine -> (machine.displayName().startsWith("Dense") ? "burning_box/solid_dense/" : "burning_box/solid/")
                        + machine.materialPath(),
                SolidBurningBoxBlock::new));
        return List.copyOf(boxes);
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            List<MachineDefinition> machines, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        return machines.stream().map(machine -> {
            DeferredBlock<T> block = BLOCKS.register(path.apply(machine), () -> factory.apply(machine));
            ITEMS.register(path.apply(machine),
                    () -> new BlockItem(block.get(), new Item.Properties().stacksTo(machine.stackSize())));
            return block;
        }).toList();
    }

    private static void registerTab(String name, List<? extends DeferredBlock<? extends MachineBlock>> blocks) {
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                .icon(() -> blocks.stream().filter(GTMachines::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> blocks.forEach(output::accept))
                .build());
    }

    private static boolean isTabIcon(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().id() == block.get().definition().creativeTab();
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SOLID_BURNING_BOX_ENTITY.get(),
                SolidBurningBoxBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BASIC_MACHINE_ENTITY.get(),
                BasicMachineBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BASIC_MACHINE_ENTITY.get(),
                BasicMachineBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, BASIC_MACHINE_ENTITY.get(),
                BasicMachineBlockEntity::energyReceiver);
    }
}
