package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.RockShape;
import gregtech.block.RockSlabBlock;
import gregtech.block.RockType;
import gregtech.block.RockTypes;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registers half blocks of all rocks in all their shapes. */
public final class GTSlabs {
    /** The original has a block for each side that a slab can be on. Only the first is ever an item. */
    private static final int ORIGINAL_SIDES = 6;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    private static final Map<RockType, Map<RockShape, DeferredBlock<RockSlabBlock>>> ROCKS = createRocks();

    private GTSlabs() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    public static Map<RockType, Map<RockShape, DeferredBlock<RockSlabBlock>>> rocks() {
        return ROCKS;
    }

    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        ROCKS.forEach((rock, shapes) -> {
            Map<Integer, Item> slabs = new HashMap<>();
            shapes.forEach((shape, slab) -> slabs.put(shape.originalMeta(), slab.asItem()));
            for (int side = 0; side < ORIGINAL_SIDES; side++) items.put(rock.originalId() + ".slab." + side, slabs);
        });
        return items;
    }

    private static Map<RockType, Map<RockShape, DeferredBlock<RockSlabBlock>>> createRocks() {
        Map<RockType, Map<RockShape, DeferredBlock<RockSlabBlock>>> rocks = new LinkedHashMap<>();
        for (RockType rock : RockTypes.withPrismarine()) {
            Map<RockShape, DeferredBlock<RockSlabBlock>> shapes = new EnumMap<>(RockShape.class);
            for (RockShape shape : RockShape.values()) {
                DeferredBlock<RockSlabBlock> slab = BLOCKS.register(rock.slabPath(shape), () -> new RockSlabBlock(rock, shape));
                ITEMS.registerSimpleBlockItem(slab);
                shapes.put(shape, slab);
            }
            rocks.put(rock, Collections.unmodifiableMap(shapes));
        }
        return Collections.unmodifiableMap(rocks);
    }
}
