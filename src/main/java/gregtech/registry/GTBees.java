package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.bee.BeeKind;
import gregtech.bee.BeeStage;
import gregtech.bee.BumblebeeItem;
import gregtech.bee.BumbliaryBlock;
import gregtech.bee.BumbliaryBlockEntity;
import gregtech.bee.BumbliaryMenu;
import gregtech.bee.Comb;
import gregtech.bee.CombItem;
import gregtech.bee.Genes;
import gregtech.bee.GenesCodec;
import gregtech.bee.HiveBlock;
import gregtech.bee.HiveBlockEntity;
import gregtech.bee.HiveLayout;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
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
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Registers bumblebees, their combs, their hives and the bumbliaries.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTBees {
    public static final String ORIGINAL_BEES = GregTech.MOD_ID + ":gt.multiitem.bumblebee";
    /** Combs are a part of the food. */
    public static final String ORIGINAL_COMBS = GregTech.MOD_ID + ":gt.multiitem.food";
    public static final int HIVE_ID = 32755;

    public static final TagKey<Item> SCOOPS = GTTools.usableAs("scoop");
    public static final TagKey<Item> COMBS = TagKey.create(Registries.ITEM, GregTech.id("combs"));
    public static final TagKey<Item> CROSSBRED_COMBS = TagKey.create(Registries.ITEM, GregTech.id("combs/crossbred"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);

    /** What a bee inherited. Those from the creative inventory get some when they are used. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Genes>> GENES = COMPONENTS.registerComponentType("genes",
            builder -> builder.persistent(GenesCodec.SAVED).networkSynchronized(GenesCodec.SENT));
    /** As RGB. It says where the hive is from. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HIVE_COLOR = COMPONENTS.registerComponentType("hive_color",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    private static final Map<BeeKind, Map<BeeStage, DeferredItem<BumblebeeItem>>> BEES = new LinkedHashMap<>();
    private static final Map<Comb, DeferredItem<CombItem>> COMB_ITEMS = new EnumMap<>(Comb.class);

    public static final DeferredBlock<HiveBlock> HIVE = BLOCKS.register("bumblehive", HiveBlock::new);
    public static final DeferredBlock<BumbliaryBlock> BUMBLIARY = bumbliary("bumbliary", "gregtech.tileentity.tools.MultiTileEntityBumbliary", HiveLayout.SIMPLE);
    public static final DeferredBlock<BumbliaryBlock> ADVANCED_BUMBLIARY =
            bumbliary("advanced_bumbliary", "gregtech.tileentity.tools.MultiTileEntityBumbliaryAdvanced", HiveLayout.ADVANCED);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HiveBlockEntity>> HIVE_ENTITY = BLOCK_ENTITIES.register("bumblehive",
            () -> BlockEntityType.Builder.of(HiveBlockEntity::new, HIVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BumbliaryBlockEntity>> BUMBLIARY_ENTITY = BLOCK_ENTITIES.register("bumbliary",
            () -> BlockEntityType.Builder.of(BumbliaryBlockEntity::new, BUMBLIARY.get(), ADVANCED_BUMBLIARY.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<BumbliaryMenu>> BUMBLIARY_MENU =
            MENUS.register("bumbliary", () -> IMenuTypeExtension.create(BumbliaryMenu::onClient));

    static {
        ITEMS.register("bumblehive", () -> new BlockItem(HIVE.get(), new Item.Properties()));
        for (BeeKind kind : BeeKind.all()) {
            Map<BeeStage, DeferredItem<BumblebeeItem>> stages = new EnumMap<>(BeeStage.class);
            for (BeeStage stage : BeeStage.values()) {
                stages.put(stage, ITEMS.register("bumblebee/" + kind.path() + "/" + stage.path(), () -> new BumblebeeItem(kind, stage)));
            }
            BEES.put(kind, stages);
        }
        for (Comb comb : Comb.values()) COMB_ITEMS.put(comb, ITEMS.register("comb/" + comb.path(), () -> new CombItem(comb)));
        TABS.register("bumblebees", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.bumblebees"))
                .icon(() -> bee(BeeKind.of(0), BeeStage.QUEEN).getDefaultInstance())
                .displayItems((parameters, output) -> {
                    Stream.of(HIVE, BUMBLIARY, ADVANCED_BUMBLIARY).forEach(output::accept);
                    COMB_ITEMS.values().forEach(output::accept);
                    bees().filter(bee -> bee.get().stage().isShown()).forEach(output::accept);
                }).build());
    }

    private GTBees() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                BUMBLIARY_ENTITY.get(), (bumbliary, side) -> bumbliary.automation()));
    }

    private static DeferredBlock<BumbliaryBlock> bumbliary(String path, String originalClass, HiveLayout layout) {
        MachineDefinition definition = MachineDefinitions.ofClass(originalClass, machine -> true).getFirst();
        DeferredBlock<BumbliaryBlock> block = BLOCKS.register(path, () -> new BumbliaryBlock(definition, layout));
        ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(definition.stackSize())));
        return block;
    }

    public static BumblebeeItem bee(BeeKind kind, BeeStage stage) {
        return BEES.get(kind).get(stage).get();
    }

    /** All 640 of them. */
    public static Stream<DeferredItem<BumblebeeItem>> bees() {
        return BEES.values().stream().flatMap(stages -> stages.values().stream());
    }

    public static CombItem comb(Comb comb) {
        return COMB_ITEMS.get(comb).get();
    }

    public static Map<Comb, DeferredItem<CombItem>> combs() {
        return Collections.unmodifiableMap(COMB_ITEMS);
    }

    public static List<DeferredBlock<BumbliaryBlock>> bumbliaries() {
        return List.of(BUMBLIARY, ADVANCED_BUMBLIARY);
    }

    /** Bees and combs by their names and damage values in the original. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<Integer, Item> bees = new HashMap<>();
        bees().forEach(bee -> bees.put(bee.get().kind().number(bee.get().stage()), bee.get()));
        Map<Integer, Item> combs = new HashMap<>();
        COMB_ITEMS.forEach((comb, item) -> combs.put(comb.number(), item.get()));
        return Map.of(ORIGINAL_BEES, bees, ORIGINAL_COMBS, combs);
    }

    static Map<Integer, Item> byMachineId() {
        return Map.of(HIVE_ID, HIVE.asItem(), BUMBLIARY.get().definition().id(), BUMBLIARY.asItem(),
                ADVANCED_BUMBLIARY.get().definition().id(), ADVANCED_BUMBLIARY.asItem());
    }
}
