package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.RockOreBlock;
import gregtech.block.RockOreType;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.block.RockTypes;
import gregtech.item.OreBlockItem;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registers the rocks that the ground is made of. */
public final class GTRocks {
    /** Translation key for the title of the creative tab. */
    public static final String TAB_TITLE = "itemGroup." + GregTech.MOD_ID + ".rocks";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<RockType, Map<RockShape, DeferredBlock<Block>>> ROCKS = createRocks();
    private static final Map<RockOreType, DeferredBlock<RockOreBlock>> ROCK_ORES = createRockOres();

    private GTRocks() {}

    public static void register(IEventBus modBus) {
        TABS.register("rocks", () -> CreativeModeTab.builder()
                .title(Component.translatable(TAB_TITLE))
                .icon(() -> ROCKS.get(RockTypes.get("GraniteBlack")).get(RockShape.STONE).toStack())
                .displayItems((parameters, output) -> {
                    ROCKS.values().forEach(shapes -> shapes.values().forEach(output::accept));
                    ROCK_ORES.values().forEach(output::accept);
                })
                .build());
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    public static Map<RockType, Map<RockShape, DeferredBlock<Block>>> rocks() {
        return ROCKS;
    }

    public static Map<RockOreType, DeferredBlock<RockOreBlock>> rockOres() {
        return ROCK_ORES;
    }

    /** The block that the original mod had under this name and damage value, or empty if it is not one of these. */
    public static Optional<DeferredBlock<? extends Block>> findOriginal(String id, int meta) {
        if (id.equals(RockOreType.ORIGINAL_ID)) {
            return meta < RockOreType.all().size() ? Optional.of(ROCK_ORES.get(RockOreType.all().get(meta))) : Optional.empty();
        }
        return RockTypes.all().stream()
                .filter(rock -> rock.originalId().equals(id) && meta < RockShape.values().length)
                .findFirst()
                .map(rock -> ROCKS.get(rock).get(RockShape.values()[meta]));
    }

    private static Map<RockType, Map<RockShape, DeferredBlock<Block>>> createRocks() {
        Map<RockType, Map<RockShape, DeferredBlock<Block>>> rocks = new LinkedHashMap<>();
        for (RockType rock : RockTypes.all()) {
            Map<RockShape, DeferredBlock<Block>> shapes = new EnumMap<>(RockShape.class);
            for (RockShape shape : RockShape.values()) {
                DeferredBlock<Block> block = BLOCKS.register(rock.blockPath(shape), rock::createBlock);
                ITEMS.registerSimpleBlockItem(block);
                shapes.put(shape, block);
            }
            rocks.put(rock, Collections.unmodifiableMap(shapes));
        }
        return Collections.unmodifiableMap(rocks);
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
