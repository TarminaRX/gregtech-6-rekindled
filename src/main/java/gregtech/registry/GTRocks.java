package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.RockBlock;
import gregtech.block.RockOreBlock;
import gregtech.block.RockOreType;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.block.RockTypes;
import gregtech.item.MaterialBlockItem;
import gregtech.item.OreBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registers the rocks that the ground is made of, and both kinds of prismarine, in all their shapes. */
public final class GTRocks {
    /** Translation key for the title of the creative tab. */
    public static final String TAB_TITLE = "itemGroup." + GregTech.MOD_ID + ".rocks";

    /** What smooth rock counts as wherever the form of a material matters, such as in an extruder. */
    private static final String SOLID_BLOCK = "blockSolid";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<RockType, Map<RockShape, DeferredBlock<RockBlock>>> ROCKS = createRocks();
    private static final Map<RockOreType, DeferredBlock<RockOreBlock>> ROCK_ORES = createRockOres();

    private GTRocks() {}

    public static void register(IEventBus modBus) {
        TABS.register("rocks", () -> CreativeModeTab.builder()
                .title(Component.translatable(TAB_TITLE))
                .icon(() -> ROCKS.get(RockTypes.get("GraniteBlack")).get(RockShape.STONE).toStack())
                .displayItems((parameters, output) -> {
                    ROCKS.values().forEach(shapes -> shapes.values().forEach(output::accept));
                    GTSlabs.rocks().values().forEach(shapes -> shapes.values().forEach(output::accept));
                    ROCK_ORES.values().forEach(output::accept);
                    GTStoneGenerators.byId().values().forEach(output::accept);
                })
                .build());
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        GTSlabs.register(modBus);
        GTStoneGenerators.register(modBus);
    }

    public static Map<RockType, Map<RockShape, DeferredBlock<RockBlock>>> rocks() {
        return ROCKS;
    }

    public static Map<RockOreType, DeferredBlock<RockOreBlock>> rockOres() {
        return ROCK_ORES;
    }

    /** Smooth rock is the solid block of its material. */
    static Optional<Item> find(MaterialForm form, Material material) {
        if (!form.name().equals(SOLID_BLOCK)) return Optional.empty();
        return ROCKS.entrySet().stream().filter(entry -> entry.getKey().material().equals(material.name()))
                .findFirst().map(entry -> entry.getValue().get(RockShape.SMOOTH).asItem());
    }

    /** The block that the original mod had under this name and damage value, or empty if it is not one of these. */
    public static Optional<DeferredBlock<? extends Block>> findOriginal(String id, int meta) {
        if (id.equals(RockOreType.ORIGINAL_ID)) {
            return meta < RockOreType.all().size() ? Optional.of(ROCK_ORES.get(RockOreType.all().get(meta))) : Optional.empty();
        }
        return ROCKS.keySet().stream()
                .filter(rock -> rock.originalId().equals(id) && meta < RockShape.values().length)
                .findFirst()
                .map(rock -> ROCKS.get(rock).get(RockShape.values()[meta]));
    }

    private static Map<RockType, Map<RockShape, DeferredBlock<RockBlock>>> createRocks() {
        Map<RockType, Map<RockShape, DeferredBlock<RockBlock>>> rocks = new LinkedHashMap<>();
        for (RockType rock : RockTypes.withPrismarine()) {
            Map<RockShape, DeferredBlock<RockBlock>> shapes = new EnumMap<>(RockShape.class);
            for (RockShape shape : RockShape.values()) {
                DeferredBlock<RockBlock> block = BLOCKS.register(rock.blockPath(shape), () -> new RockBlock(rock, shape));
                ITEMS.register(rock.blockPath(shape), () -> createItem(rock, shape, block.get()));
                shapes.put(shape, block);
            }
            rocks.put(rock, Collections.unmodifiableMap(shapes));
        }
        return Collections.unmodifiableMap(rocks);
    }

    private static BlockItem createItem(RockType rock, RockShape shape, RockBlock block) {
        if (shape != RockShape.SMOOTH) return new BlockItem(block, new Item.Properties());
        MaterialCatalog catalog = MaterialCatalog.get();
        return new MaterialBlockItem(block, catalog.form(SOLID_BLOCK), catalog.material(rock.material()), Item.DEFAULT_MAX_STACK_SIZE);
    }

    private static Map<RockOreType, DeferredBlock<RockOreBlock>> createRockOres() {
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<RockOreType, DeferredBlock<RockOreBlock>> ores = new LinkedHashMap<>();
        for (RockOreType type : RockOreType.all()) {
            DeferredBlock<RockOreBlock> block = BLOCKS.register(type.blockPath(), () -> new RockOreBlock(type));
            // The original counts these blocks as dense ore.
            ITEMS.register(type.blockPath(), () ->
                    new OreBlockItem(block.get(), catalog.form("oreDense"), catalog.material(type.material())));
            ores.put(type, block);
        }
        return Collections.unmodifiableMap(ores);
    }
}
