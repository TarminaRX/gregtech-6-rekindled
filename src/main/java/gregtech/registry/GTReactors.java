package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.tool.GeigerCounterItem;
import gregtech.machine.reactor.GeigerSensorBlock;
import gregtech.machine.reactor.GeigerSensorBlockEntity;
import gregtech.machine.reactor.LargeReactorCoreBlockEntity;
import gregtech.machine.reactor.Radiation;
import gregtech.machine.reactor.ReactorCoreBlock;
import gregtech.machine.reactor.ReactorCoreBlockEntity;
import gregtech.machine.reactor.ReactorRodBlock;
import gregtech.machine.reactor.ReactorRodBlockEntity;
import gregtech.machine.reactor.ReactorRodItem;
import gregtech.machine.reactor.RodState;
import gregtech.machine.reactor.RodType;
import gregtech.machine.reactor.RodType.Kind;
import gregtech.machine.reactor.RodTypes;
import gregtech.machine.reactor.SensorSettings;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registers reactor cores, their rods, and geiger counters as item and as sensor.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTReactors {
    public static final int EMPTY_GEIGER_COUNTER_ID = 10001;
    public static final int GEIGER_COUNTER_ID = 10002;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    public static final DeferredBlock<ReactorCoreBlock> SMALL_CORE = BLOCKS.register("reactor/core_1x1", () -> new ReactorCoreBlock(only("MultiTileEntityReactorCore1x1"), 1));
    public static final DeferredBlock<ReactorCoreBlock> LARGE_CORE = BLOCKS.register("reactor/core_2x2", () -> new ReactorCoreBlock(only("MultiTileEntityReactorCore2x2"), 4));
    public static final DeferredBlock<GeigerSensorBlock> GEIGER_SENSOR = BLOCKS.register("sensor/geiger_counter", () -> new GeigerSensorBlock(only("MultiTileEntityGeigerCounter")));

    private static final Map<Integer, DeferredBlock<ReactorRodBlock>> RODS = registerRods();

    public static final DeferredItem<Item> EMPTY_GEIGER_COUNTER = ITEMS.register("empty_geiger_counter", EmptyCounter::new);
    public static final DeferredItem<GeigerCounterItem> GEIGER_COUNTER = ITEMS.register("geiger_counter", GeigerCounterItem::new);

    private static final int SUIT_DURABILITY = 128;
    /** Only good against radiation. */
    private static final DeferredHolder<ArmorMaterial, ArmorMaterial> SUIT_MATERIAL = ARMOR_MATERIALS.register("radiation_suit", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 1, ArmorItem.Type.CHESTPLATE, 1, ArmorItem.Type.LEGGINGS, 1, ArmorItem.Type.BOOTS, 1), 0, SoundEvents.ARMOR_EQUIP_GENERIC,
            () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(GregTech.id("radiation_suit"))), 0, 0));
    private static final Map<ArmorItem.Type, DeferredItem<ArmorItem>> RADIATION_SUIT = registerSuit();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorCoreBlockEntity>> SMALL_CORE_ENTITY = BLOCK_ENTITIES.register("reactor_core_1x1",
            () -> BlockEntityType.Builder.of((pos, state) -> new ReactorCoreBlockEntity(GTReactors.SMALL_CORE_ENTITY.get(), pos, state), SMALL_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeReactorCoreBlockEntity>> LARGE_CORE_ENTITY = BLOCK_ENTITIES.register("reactor_core_2x2",
            () -> BlockEntityType.Builder.of(LargeReactorCoreBlockEntity::new, LARGE_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorRodBlockEntity>> ROD_ENTITY = BLOCK_ENTITIES.register("reactor_rod",
            () -> BlockEntityType.Builder.of(ReactorRodBlockEntity::new, RODS.values().stream().map(DeferredBlock::get)
                    .filter(rod -> rod.type().kind().hasState()).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeigerSensorBlockEntity>> GEIGER_SENSOR_ENTITY = BLOCK_ENTITIES.register("geiger_counter_sensor",
            () -> BlockEntityType.Builder.of(GeigerSensorBlockEntity::new, GEIGER_SENSOR.get()).build(null));

    /** What has become of a rod in a reactor. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RodState>> ROD_STATE = COMPONENTS.registerComponentType("reactor_rod_state",
            builder -> builder.persistent(RodState.CODEC).networkSynchronized(RodState.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SensorSettings>> SENSOR_SETTINGS = COMPONENTS.registerComponentType("sensor_settings",
            builder -> builder.persistent(SensorSettings.CODEC).networkSynchronized(SensorSettings.STREAM_CODEC));

    /** How much radiation a player has collected, up to {@link Radiation#HIGHEST_DOSE}. Only dying makes it go away. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> RADIATION_DOSE = ATTACHMENTS.register("radiation_dose",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT, dose -> dose != 0).build());

    static {
        ITEMS.register("reactor/core_1x1", () -> coreItem(SMALL_CORE.get()));
        ITEMS.register("reactor/core_2x2", () -> coreItem(LARGE_CORE.get()));
        ITEMS.register("sensor/geiger_counter", () -> new BlockItem(GEIGER_SENSOR.get(), new Item.Properties().stacksTo(GEIGER_SENSOR.get().definition().stackSize())));
        TABS.register("reactors", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.reactors"))
                .icon(LARGE_CORE::toStack)
                .displayItems((parameters, output) -> {
                    output.accept(LARGE_CORE);
                    output.accept(SMALL_CORE);
                    RODS.values().forEach(output::accept);
                    output.accept(EMPTY_GEIGER_COUNTER);
                    output.accept(GEIGER_COUNTER);
                    output.accept(GEIGER_SENSOR);
                    RADIATION_SUIT.values().forEach(output::accept);
                }).build());
    }

    private GTReactors() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        ARMOR_MATERIALS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTReactors::registerCapabilities);
    }

    public static List<DeferredBlock<ReactorCoreBlock>> cores() {
        return List.of(SMALL_CORE, LARGE_CORE);
    }

    /** All rods by their number in the original. */
    public static Map<Integer, DeferredBlock<ReactorRodBlock>> rods() {
        return RODS;
    }

    /** @param number in the original */
    public static DeferredBlock<ReactorRodBlock> rod(int number) {
        DeferredBlock<ReactorRodBlock> rod = RODS.get(number);
        if (rod == null) throw new IllegalArgumentException("No reactor rod has the number " + number);
        return rod;
    }

    /** All blocks by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        Map<Integer, DeferredBlock<?>> blocks = new HashMap<>(RODS);
        cores().forEach(core -> blocks.put(core.get().definition().id(), core));
        blocks.put(GEIGER_SENSOR.get().definition().id(), GEIGER_SENSOR);
        return blocks;
    }

    /** The counters by their number among the original's small things. */
    public static Map<Integer, DeferredItem<? extends Item>> countersById() {
        return Map.of(EMPTY_GEIGER_COUNTER_ID, EMPTY_GEIGER_COUNTER, GEIGER_COUNTER_ID, GEIGER_COUNTER);
    }

    /** The four pieces that protect together. */
    public static Map<ArmorItem.Type, DeferredItem<ArmorItem>> radiationSuit() {
        return RADIATION_SUIT;
    }

    /** The suit by its names in the original. */
    static Map<String, Item> suitByOriginalName() {
        Map<ArmorItem.Type, String> names = Map.of(ArmorItem.Type.HELMET, "head", ArmorItem.Type.CHESTPLATE, "chest", ArmorItem.Type.LEGGINGS, "legs", ArmorItem.Type.BOOTS, "boots");
        Map<String, Item> suit = new HashMap<>();
        RADIATION_SUIT.forEach((type, piece) -> suit.put(GregTech.MOD_ID + ":gt.armor.hazmat.radiation." + names.get(type), piece.get()));
        return suit;
    }

    private static Map<ArmorItem.Type, DeferredItem<ArmorItem>> registerSuit() {
        Map<ArmorItem.Type, DeferredItem<ArmorItem>> suit = new EnumMap<>(ArmorItem.Type.class);
        for (ArmorItem.Type piece : List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS)) {
            suit.put(piece, ITEMS.register("radiation_suit/" + piece.getName(), () -> new SuitPiece(piece)));
        }
        return Collections.unmodifiableMap(suit);
    }

    private static BlockItem coreItem(ReactorCoreBlock core) {
        return new BlockItem(core, new Item.Properties().stacksTo(core.definition().stackSize()));
    }

    private static MachineDefinition only(String originalClass) {
        List<MachineDefinition> all = MachineDefinitions.ofClass(originalClass, definition -> true);
        if (all.size() != 1) throw new IllegalStateException("Not one " + originalClass + " but " + all.size());
        return all.getFirst();
    }

    private static Map<Integer, DeferredBlock<ReactorRodBlock>> registerRods() {
        Map<Integer, DeferredBlock<ReactorRodBlock>> rods = new LinkedHashMap<>();
        MachineDefinitions.matching(machine -> RodTypes.all().containsKey(machine.id())).forEach(machine -> {
            String path = "reactor/rod/" + pathOf(RodTypes.get(machine.id()), machine);
            DeferredBlock<ReactorRodBlock> block = BLOCKS.register(path, () -> new ReactorRodBlock(machine));
            ITEMS.register(path, () -> new ReactorRodItem(block.get()));
            rods.put(machine.id(), block);
        });
        return Collections.unmodifiableMap(rods);
    }

    /** Such as {@code fuel/uranium_235}. There is only one rod of each kind without fuel. */
    private static String pathOf(RodType type, MachineDefinition machine) {
        boolean isOnlyOne = type.kind() == Kind.EMPTY || type.kind() == Kind.ABSORBER || type.kind() == Kind.REFLECTOR || type.kind() == Kind.MODERATOR;
        if (isOnlyOne) return type.kind().path();
        String material = machine.displayName().replaceFirst("^Depleted ", "").replaceFirst(" (Fuel|Breeder|Enriched) Rod$", "");
        return type.kind().path() + "/" + material.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        List.of(SMALL_CORE_ENTITY, LARGE_CORE_ENTITY).forEach(type -> {
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type.get(), ReactorCoreBlockEntity::fluidAccess);
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type.get(), ReactorCoreBlockEntity::itemAccess);
        });
    }

    private static final class SuitPiece extends ArmorItem {
        SuitPiece(Type piece) {
            super(SUIT_MATERIAL, piece, new Properties().durability(SUIT_DURABILITY));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.gregtech.radiation_suit").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Needs to be filled with a noble gas first. */
    private static final class EmptyCounter extends Item {
        EmptyCounter() {
            super(new Properties());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        }
    }
}
