package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.misc.BarsBlock;
import gregtech.block.misc.BarsItem;
import gregtech.block.misc.BarsType;
import gregtech.block.misc.CertificateBlock;
import gregtech.block.misc.CertificateBlockEntity;
import gregtech.block.misc.CertificateItem;
import gregtech.block.misc.CoinBlock;
import gregtech.block.misc.CoinBlockEntity;
import gregtech.block.misc.CoinData;
import gregtech.block.misc.CoinItem;
import gregtech.block.misc.CoinPicture;
import gregtech.block.misc.GregOLanternBlock;
import gregtech.block.misc.LaidItemsBlock;
import gregtech.block.misc.LaidItemsBlockEntity;
import gregtech.block.misc.LaidKind;
import gregtech.block.misc.MagicFieldAbsorberBlock;
import gregtech.block.misc.MagicFieldAbsorberBlockEntity;
import gregtech.block.misc.SpikeBlock;
import gregtech.block.misc.SpikeType;
import gregtech.block.misc.WallSpikeBlock;
import gregtech.block.misc.portal.MiniPortalBlock;
import gregtech.block.misc.portal.MiniPortalBlockEntity;
import gregtech.block.misc.portal.PortalKind;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.ResourceNames;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Registers spikes, bars, coins, small portals and everything else that belongs to nothing larger.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTMiscBlocks {
    public static final int LANTERN_ID = 32_758;
    public static final int CERTIFICATE_ID = 32_764;
    /** The damage values of the original for spikes on a wall, in all directions, and falling, after that of the material. */
    private static final int BLOCK_META = 6;
    private static final int FALLING_META = 7;
    private static final int UNITS_PER_SPIKES = 9;
    /** Coins of these exist although nobody can make small plates of them. */
    private static final Set<String> ALWAYS_COINED = Set.of("Copper", "Silver", "Gold", "Platinum");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** The three shapes that spikes of one material come in. */
    public record Spikes(DeferredBlock<WallSpikeBlock> wall, DeferredBlock<SpikeBlock> block, DeferredBlock<SpikeBlock> falling) {
        public List<DeferredBlock<? extends Block>> all() {
            return List.of(wall, block, falling);
        }
    }

    private static final Map<SpikeType, Spikes> SPIKES = registerSpikes();
    private static final Map<BarsType, DeferredBlock<BarsBlock>> BARS = registerBars();
    private static final Map<LaidKind, DeferredBlock<LaidItemsBlock>> LAID_ITEMS = registerLaidItems();
    private static final Map<PortalKind, DeferredBlock<MiniPortalBlock>> MINI_PORTALS = registerMiniPortals();

    public static final DeferredBlock<CoinBlock> COIN = BLOCKS.register("coin", CoinBlock::new);
    private static final Map<Material, DeferredItem<CoinItem>> COIN_ITEMS = registerCoins();
    /** What is embossed on a coin. Those from a mold have nothing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CoinPicture>> COIN_PICTURE =
            COMPONENTS.registerComponentType("coin_picture", builder -> builder.persistent(CoinPicture.CODEC).networkSynchronized(CoinPicture.STREAM_CODEC).cacheEncoding());

    public static final DeferredBlock<CertificateBlock> CERTIFICATE = BLOCKS.register("certificate", CertificateBlock::new);
    public static final DeferredBlock<GregOLanternBlock> GREG_O_LANTERN = BLOCKS.register("greg_o_lantern", GregOLanternBlock::new);
    public static final DeferredBlock<MagicFieldAbsorberBlock> MAGIC_FIELD_ABSORBER = BLOCKS.register("magic_field_absorber",
            () -> new MagicFieldAbsorberBlock(MachineDefinitions.ofClass("MultiTileEntityMagicFieldAbsorber", machine -> true).getFirst()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaidItemsBlockEntity>> LAID_ITEMS_ENTITY = BLOCK_ENTITIES.register("placed_items",
            () -> BlockEntityType.Builder.of(LaidItemsBlockEntity::new, blocks(LAID_ITEMS.values())).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoinBlockEntity>> COIN_ENTITY = BLOCK_ENTITIES.register("coin",
            () -> BlockEntityType.Builder.of(CoinBlockEntity::new, COIN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CertificateBlockEntity>> CERTIFICATE_ENTITY = BLOCK_ENTITIES.register("certificate",
            () -> BlockEntityType.Builder.of(CertificateBlockEntity::new, CERTIFICATE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MiniPortalBlockEntity>> MINI_PORTAL_ENTITY = BLOCK_ENTITIES.register("mini_portal",
            () -> BlockEntityType.Builder.of(MiniPortalBlockEntity::new, blocks(MINI_PORTALS.values())).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MagicFieldAbsorberBlockEntity>> MAGIC_FIELD_ABSORBER_ENTITY = BLOCK_ENTITIES.register("magic_field_absorber",
            () -> BlockEntityType.Builder.of(MagicFieldAbsorberBlockEntity::new, MAGIC_FIELD_ABSORBER.get()).build(null));

    static {
        ITEMS.register("certificate", () -> new CertificateItem(CERTIFICATE.get()));
        ITEMS.registerSimpleBlockItem(GREG_O_LANTERN);
        ITEMS.register("magic_field_absorber", () -> new BlockItem(MAGIC_FIELD_ABSORBER.get(), new Item.Properties().stacksTo(MAGIC_FIELD_ABSORBER.get().definition().stackSize())));
        TABS.register("coins", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech.coins"))
                .icon(() -> coins(CoinData.ancient(MaterialCatalog.get().material("Gold")), 1))
                .displayItems((parameters, output) -> ancientCoins().forEach(output::accept)).build());
        TABS.register("portals", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.gregtech.portals"))
                .icon(() -> MINI_PORTALS.get(PortalKind.NETHER).toStack())
                .displayItems((parameters, output) -> MINI_PORTALS.values().forEach(output::accept)).build());
    }

    private GTMiscBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTMiscBlocks::registerCapabilities);
        modBus.addListener(GTMiscBlocks::addToCreativeTabs);
    }

    // What there is

    public static Map<SpikeType, Spikes> spikes() {
        return SPIKES;
    }

    public static Map<BarsType, DeferredBlock<BarsBlock>> bars() {
        return BARS;
    }

    public static Map<LaidKind, DeferredBlock<LaidItemsBlock>> laidItems() {
        return LAID_ITEMS;
    }

    public static DeferredBlock<LaidItemsBlock> laidItems(LaidKind kind) {
        return LAID_ITEMS.get(kind);
    }

    public static Map<PortalKind, DeferredBlock<MiniPortalBlock>> miniPortals() {
        return MINI_PORTALS;
    }

    public static ItemStack coins(CoinData coin, int count) {
        DeferredItem<CoinItem> item = COIN_ITEMS.get(coin.materialUsed());
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = item.toStack(count);
        if (!coin.picture().equals(CoinPicture.SMOOTH)) stack.set(COIN_PICTURE, coin.picture());
        return stack;
    }

    /** One coin of every metal, as they are found in old chests. */
    public static Stream<ItemStack> ancientCoins() {
        return COIN_ITEMS.keySet().stream().filter(material -> !material.hidden() || ALWAYS_COINED.contains(material.name())).map(material -> coins(CoinData.ancient(material), 1));
    }

    /** By what they are made of. A mold makes them of every small plate. */
    public static Map<Material, DeferredItem<CoinItem>> coinItems() {
        return COIN_ITEMS;
    }

    // Registration

    private static Map<SpikeType, Spikes> registerSpikes() {
        Map<SpikeType, Spikes> spikes = new EnumMap<>(SpikeType.class);
        for (SpikeType type : SpikeType.values()) {
            String path = "spikes/" + type.path();
            Spikes shapes = new Spikes(BLOCKS.register(path, () -> new WallSpikeBlock(type)), BLOCKS.register(path + "_block", () -> new SpikeBlock(type, false)),
                    BLOCKS.register(path + "_falling_block", () -> new SpikeBlock(type, true)));
            shapes.all().forEach(ITEMS::registerSimpleBlockItem);
            spikes.put(type, shapes);
        }
        return Collections.unmodifiableMap(spikes);
    }

    private static Map<BarsType, DeferredBlock<BarsBlock>> registerBars() {
        Map<BarsType, DeferredBlock<BarsBlock>> bars = new EnumMap<>(BarsType.class);
        for (BarsType type : BarsType.values()) {
            String path = "bars/" + type.path();
            DeferredBlock<BarsBlock> block = BLOCKS.register(path, () -> new BarsBlock(type));
            ITEMS.register(path, () -> new BarsItem(block.get()));
            bars.put(type, block);
        }
        return Collections.unmodifiableMap(bars);
    }

    private static Map<Material, DeferredItem<CoinItem>> registerCoins() {
        Set<Material> small = GTMaterialItems.all().getOrDefault(MaterialCatalog.get().form("plateTiny"), Map.of()).keySet();
        Map<Material, DeferredItem<CoinItem>> coins = new LinkedHashMap<>();
        for (Material material : MaterialCatalog.get().materials()) {
            if (!small.contains(material) && !ALWAYS_COINED.contains(material.name())) continue;
            coins.put(material, ITEMS.register("coin/" + ResourceNames.toSnakeCase(material.name()), () -> new CoinItem(COIN.get(), material)));
        }
        return Collections.unmodifiableMap(coins);
    }

    private static Map<LaidKind, DeferredBlock<LaidItemsBlock>> registerLaidItems() {
        Map<LaidKind, DeferredBlock<LaidItemsBlock>> laid = new EnumMap<>(LaidKind.class);
        for (LaidKind kind : LaidKind.values()) laid.put(kind, BLOCKS.register(kind.path(), () -> new LaidItemsBlock(kind)));
        return Collections.unmodifiableMap(laid);
    }

    private static Map<PortalKind, DeferredBlock<MiniPortalBlock>> registerMiniPortals() {
        Map<PortalKind, DeferredBlock<MiniPortalBlock>> portals = new EnumMap<>(PortalKind.class);
        for (PortalKind kind : PortalKind.values()) {
            DeferredBlock<MiniPortalBlock> block = BLOCKS.register(kind.path(), () -> new MiniPortalBlock(kind));
            ITEMS.registerSimpleBlockItem(block, new Item.Properties().stacksTo(16));
            portals.put(kind, block);
        }
        return Collections.unmodifiableMap(portals);
    }

    private static Block[] blocks(Collection<? extends DeferredBlock<? extends Block>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MINI_PORTAL_ENTITY.get(), MiniPortalBlockEntity::items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MINI_PORTAL_ENTITY.get(), MiniPortalBlockEntity::fluids);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, MINI_PORTAL_ENTITY.get(), MiniPortalBlockEntity::energy);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            SPIKES.values().forEach(spikes -> spikes.all().forEach(event::accept));
            BARS.values().forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(GREG_O_LANTERN);
            event.accept(CERTIFICATE);
            event.accept(MAGIC_FIELD_ABSORBER);
        }
    }

    // What they were

    static Map<Integer, Item> byMachineId() {
        Map<Integer, Item> items = new HashMap<>(Map.of(LANTERN_ID, GREG_O_LANTERN.asItem(), CERTIFICATE_ID, CERTIFICATE.asItem(),
                MAGIC_FIELD_ABSORBER.get().definition().id(), MAGIC_FIELD_ABSORBER.asItem()));
        MINI_PORTALS.forEach((kind, portal) -> items.put(kind.originalNumber(), portal.asItem()));
        return items;
    }

    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        SPIKES.forEach((type, spikes) -> items.computeIfAbsent(type.originalId(), id -> new HashMap<>()).putAll(Map.of(
                type.originalMeta(), spikes.wall.asItem(), type.originalMeta() + BLOCK_META, spikes.block.asItem(), type.originalMeta() + FALLING_META, spikes.falling.asItem())));
        BARS.forEach((type, bars) -> items.put(type.originalId(), Map.of(0, bars.asItem())));
        return items;
    }

    /** What they melt into. The export has those of the machines. */
    public static Map<Item, List<MaterialAmount>> contents() {
        Map<Item, List<MaterialAmount>> contents = new HashMap<>();
        SPIKES.forEach((type, spikes) -> spikes.all().forEach(block ->
                contents.put(block.asItem(), List.of(new MaterialAmount(type.material().name(), UNITS_PER_SPIKES * MaterialUnits.UNIT)))));
        BARS.forEach((type, bars) -> contents.put(bars.asItem(), List.of(new MaterialAmount(type.material().name(), MaterialUnits.UNIT))));
        return contents;
    }
}
