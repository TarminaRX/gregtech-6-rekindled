package gregtech.registry;

import gregtech.GregTech;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.tank.BarrelBlock;
import gregtech.machine.tank.BarrelBlock.Kind;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.machine.tank.BarrelItem;
import gregtech.machine.tank.FittingBlock;
import gregtech.machine.tank.FittingItem;
import gregtech.machine.tank.FunnelBlock;
import gregtech.machine.tank.MeasuringPotBlock;
import gregtech.machine.tank.MeasuringPotBlockEntity;
import gregtech.machine.tank.MeasuringPotItem;
import gregtech.machine.tank.TapBlock;
import gregtech.recipe.FermenterRecipes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers barrels, the taps and funnels to use them with, and small containers for the hand.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTTanks {
    private static final int TAB_ICON = 32719;
    private static final int PLASTIC_TAP = 32729;
    private static final int PLASTIC_FUNNEL = 32724;
    /**
     * The four cheap wooden barrels only differ in the metal of their hoops, which their name does not tell. Everything
     * else about them is the same.
     */
    private static final Map<Integer, String> HOOPS_OF_CHEAP_BARRELS =
            Map.of(32733, "lead", 32752, "bismuth", 32753, "bronze", 32754, "brass");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final List<DeferredBlock<BarrelBlock>> BARRELS =
            Arrays.stream(Kind.values()).flatMap(kind -> registerBarrels(kind).stream()).toList();
    private static final List<DeferredBlock<TapBlock>> TAPS = registerAll("MultiTileEntityFluidTap",
            machine -> "tap/" + nameWithout(machine, " Tap"),
            machine -> new TapBlock(machine, machine.id() == PLASTIC_TAP), FittingItem::new);
    private static final List<DeferredBlock<FunnelBlock>> FUNNELS = registerAll("MultiTileEntityFluidFunnel",
            machine -> "funnel/" + nameWithout(machine, " Funnel"),
            machine -> new FunnelBlock(machine, machine.id() == PLASTIC_FUNNEL), FittingItem::new);
    private static final List<DeferredBlock<MeasuringPotBlock>> MEASURING_POTS = registerAll("MultiTileEntityMeasuringPot",
            machine -> "measuring_pot/" + nameWithout(machine, " Measuring Pot"), MeasuringPotBlock::new, MeasuringPotItem::new);

    /** The only one of the original's bottles so far, because a thermometer needs it. */
    public static final DeferredItem<Item> MERCURY_BOTTLE =
            ITEMS.registerSimpleItem("mercury_bottle", new Item.Properties().craftRemainder(Items.GLASS_BOTTLE));
    public static final DeferredItem<Item> CLAY_TAP = ITEMS.registerSimpleItem("clay_tap");
    public static final DeferredItem<Item> CLAY_FUNNEL = ITEMS.registerSimpleItem("clay_funnel");
    public static final DeferredItem<Item> CLAY_MEASURING_POT = ITEMS.registerSimpleItem("clay_measuring_pot");
    /** Everything of soft clay, by its number in the original. */
    private static final Map<Integer, DeferredItem<Item>> CLAY =
            Map.of(987, CLAY_TAP, 988, CLAY_FUNNEL, 997, CLAY_MEASURING_POT);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BarrelBlockEntity>> BARREL_ENTITY =
            BLOCK_ENTITIES.register("barrel", () -> BlockEntityType.Builder
                    .of(BarrelBlockEntity::new, toArray(BARRELS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MeasuringPotBlockEntity>> MEASURING_POT_ENTITY =
            BLOCK_ENTITIES.register("measuring_pot", () -> BlockEntityType.Builder
                    .of(MeasuringPotBlockEntity::new, toArray(MEASURING_POTS)).build(null));

    static {
        TABS.register("fluid_containers", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.fluid_containers"))
                .icon(() -> BARRELS.stream().filter(barrel -> barrel.get().definition().id() == TAB_ICON).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> {
                    MEASURING_POTS.forEach(output::accept);
                    BARRELS.forEach(output::accept);
                    output.accept(CLAY_MEASURING_POT);
                    output.accept(MERCURY_BOTTLE);
                })
                .build());
    }

    private GTTanks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTTanks::registerCapabilities);
        modBus.addListener(GTTanks::addToCreativeTab);
        modBus.addListener(GTTanks::loadAtStartup);
    }

    /** Finds mistakes in the data now instead of when the first barrel is filled. */
    private static void loadAtStartup(FMLCommonSetupEvent event) {
        FluidContainers.load();
        FermenterRecipes.load();
    }

    public static List<DeferredBlock<BarrelBlock>> barrels() {
        return BARRELS;
    }

    public static List<DeferredBlock<TapBlock>> taps() {
        return TAPS;
    }

    public static List<DeferredBlock<FunnelBlock>> funnels() {
        return FUNNELS;
    }

    public static Stream<DeferredBlock<? extends FittingBlock>> fittings() {
        return Stream.concat(TAPS.stream(), FUNNELS.stream());
    }

    public static List<DeferredBlock<MeasuringPotBlock>> measuringPots() {
        return MEASURING_POTS;
    }

    public static Map<Integer, DeferredItem<Item>> clayPartsById() {
        return CLAY;
    }

    /** All blocks, by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        Map<Integer, DeferredBlock<?>> blocks = new LinkedHashMap<>();
        BARRELS.forEach(block -> blocks.put(block.get().definition().id(), block));
        fittings().forEach(block -> blocks.put(block.get().definition().id(), block));
        MEASURING_POTS.forEach(block -> blocks.put(block.get().definition().id(), block));
        return Collections.unmodifiableMap(blocks);
    }

    private static List<DeferredBlock<BarrelBlock>> registerBarrels(Kind kind) {
        return registerAll(kind.originalClass(), machine -> switch (kind) {
            case DRUM -> "drum/" + nameWithout(machine, " Drum");
            case CANISTER -> "plastic_canister";
            case WOODEN -> machine.displayName().endsWith("(Cheap)")
                    ? "barrel/wooden_with_" + Objects.requireNonNull(HOOPS_OF_CHEAP_BARRELS.get(machine.id())) + "_hoops"
                    : "barrel/" + nameWithout(machine, " Barrel");
        }, machine -> new BarrelBlock(kind, machine), BarrelItem::new);
    }

    private static String nameWithout(MachineDefinition machine, String kind) {
        if (!machine.displayName().endsWith(kind)) throw new IllegalStateException("Not a" + kind + ": " + machine.displayName());
        return machine.displayName().replace(kind, "").toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static <T extends Block> List<DeferredBlock<T>> registerAll(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> block, Function<T, Item> item) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            DeferredBlock<T> registered = BLOCKS.register(path.apply(machine), () -> block.apply(machine));
            ITEMS.register(path.apply(machine), () -> item.apply(registered.get()));
            return registered;
        }).toList();
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) return;
        fittings().forEach(event::accept);
        event.accept(CLAY_TAP);
        event.accept(CLAY_FUNNEL);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BARREL_ENTITY.get(), BarrelBlockEntity::fluidAccess);
        BARRELS.forEach(barrel -> event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> BarrelItem.fluidAccess(stack), barrel));
        MEASURING_POTS.forEach(pot -> event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> MeasuringPotItem.fluidAccess(stack), pot));
    }
}
