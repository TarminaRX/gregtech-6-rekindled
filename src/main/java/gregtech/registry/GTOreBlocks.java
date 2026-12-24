package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.OreBlockType;
import gregtech.block.OreBlockTypes;
import gregtech.item.OreBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registers one block and its item for every combination of material and {@link OreBlockType}. */
public final class GTOreBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<OreBlockType, Map<Material, DeferredBlock<Block>>> BY_TYPE = createAll();

    private GTOreBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    /** All ore blocks, in the original order of the materials. */
    public static Map<OreBlockType, Map<Material, DeferredBlock<Block>>> all() {
        return BY_TYPE;
    }

    private static Map<OreBlockType, Map<Material, DeferredBlock<Block>>> createAll() {
        Map<OreBlockType, Map<Material, DeferredBlock<Block>>> byType = new LinkedHashMap<>();
        for (OreBlockType type : OreBlockTypes.all()) {
            Map<Material, DeferredBlock<Block>> byMaterial = new LinkedHashMap<>();
            MaterialCatalog.get().materialsWithBlock(type.form())
                    .forEach(material -> byMaterial.put(material, create(type, material)));
            byType.put(type, Collections.unmodifiableMap(byMaterial));
        }
        return Collections.unmodifiableMap(byType);
    }

    private static DeferredBlock<Block> create(OreBlockType type, Material material) {
        DeferredBlock<Block> block = BLOCKS.register(type.blockPath(material), () -> type.createBlock(material));
        ITEMS.register(type.blockPath(material), () -> new OreBlockItem(block.get(), type.form(), material));
        return block;
    }
}
