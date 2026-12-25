package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.plant.FlowerType;
import gregtech.block.plant.GlowtusBlock;
import gregtech.block.plant.IndicatorFlowerBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Registers the flowers that show where ores are, their pots, and glowtus in all colours. */
public final class GTPlants {
    private static final String GLOWTUS_ID = "gregtech:gt.block.lilypad.glowtus";
    /** By damage value in the original. */
    public static final List<String> GLOWTUS_COLORS = List.of("Black", "Red", "Green", "Brown", "Blue", "Purple", "Cyan", "Light Gray",
            "Gray", "Pink", "Lime", "Yellow", "Light Blue", "Magenta", "Orange", "White");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    private static final Map<FlowerType, DeferredBlock<IndicatorFlowerBlock>> FLOWERS = new LinkedHashMap<>();
    private static final Map<FlowerType, DeferredBlock<FlowerPotBlock>> POTS = new LinkedHashMap<>();
    /** In the order of {@link #GLOWTUS_COLORS}. */
    private static final List<DeferredBlock<GlowtusBlock>> GLOWTUS = GLOWTUS_COLORS.stream().map(GTPlants::createGlowtus).toList();

    static {
        FlowerType.ALL.forEach(GTPlants::createFlower);
    }

    private GTPlants() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(GTPlants::fillPots));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() != CreativeModeTabs.NATURAL_BLOCKS) return;
            FLOWERS.values().forEach(event::accept);
            GLOWTUS.forEach(event::accept);
        });
    }

    public static Map<FlowerType, DeferredBlock<IndicatorFlowerBlock>> flowers() {
        return Collections.unmodifiableMap(FLOWERS);
    }

    public static Map<FlowerType, DeferredBlock<FlowerPotBlock>> pots() {
        return Collections.unmodifiableMap(POTS);
    }

    public static List<DeferredBlock<GlowtusBlock>> glowtus() {
        return GLOWTUS;
    }

    /** The flower that the original's world generation means. */
    public static IndicatorFlowerBlock flower(String originalId, int meta) {
        return FLOWERS.entrySet().stream().filter(entry -> entry.getKey().originalId().equals(originalId) && entry.getKey().meta() == meta)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No flower " + originalId + ":" + meta)).getValue().get();
    }

    /** Every item, by its name and damage value in the original. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        FLOWERS.forEach((type, flower) -> items.computeIfAbsent(type.originalId(), id -> new HashMap<>()).put(type.meta(), flower.asItem()));
        Map<Integer, Item> colors = new HashMap<>();
        for (int meta = 0; meta < GLOWTUS.size(); meta++) colors.put(meta, GLOWTUS.get(meta).asItem());
        items.put(GLOWTUS_ID, colors);
        return items;
    }

    private static void createFlower(FlowerType type) {
        DeferredBlock<IndicatorFlowerBlock> flower = BLOCKS.register("flower/" + type.name(), () -> new IndicatorFlowerBlock(type));
        ITEMS.register("flower/" + type.name(), () -> new BlockItem(flower.get(), new Item.Properties()));
        FLOWERS.put(type, flower);
        POTS.put(type, BLOCKS.register("potted_flower/" + type.name(), () -> new FlowerPotBlock(
                () -> (FlowerPotBlock) Blocks.FLOWER_POT, flower, BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWER_POT))));
    }

    private static void fillPots() {
        FLOWERS.forEach((type, flower) -> ((FlowerPotBlock) Blocks.FLOWER_POT).addPlant(flower.getId(), POTS.get(type)));
    }

    private static DeferredBlock<GlowtusBlock> createGlowtus(String color) {
        String path = "glowtus/" + color.toLowerCase(Locale.ROOT).replace(' ', '_');
        DeferredBlock<GlowtusBlock> glowtus = BLOCKS.register(path, GlowtusBlock::new);
        ITEMS.register(path, () -> new PlaceOnWaterBlockItem(glowtus.get(), new Item.Properties()));
        return glowtus;
    }
}
