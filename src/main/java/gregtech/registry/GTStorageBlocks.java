package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.item.StorageBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Registers one block and its item for every combination of material and {@link StorageBlockType}, crates included. */
public final class GTStorageBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<MaterialForm, Map<Material, DeferredBlock<StorageBlock>>> BY_FORM = createAll();

    private GTStorageBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    /** All but cast blocks, which are in {@link GTCasings}, in the original order of the materials. */
    public static Map<MaterialForm, Map<Material, DeferredBlock<StorageBlock>>> all() {
        return BY_FORM;
    }

    public static Stream<DeferredBlock<StorageBlock>> stream() {
        return BY_FORM.values().stream().flatMap(blocks -> blocks.values().stream());
    }

    public static Optional<DeferredBlock<StorageBlock>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    private static Map<MaterialForm, Map<Material, DeferredBlock<StorageBlock>>> createAll() {
        Map<MaterialForm, Map<Material, DeferredBlock<StorageBlock>>> byForm = new LinkedHashMap<>();
        for (StorageBlockType type : StorageBlockType.ALL) {
            Map<Material, DeferredBlock<StorageBlock>> byMaterial = new LinkedHashMap<>();
            MaterialCatalog.get().materialsWithBlock(type.form()).forEach(material -> byMaterial.put(material, create(type, material)));
            byForm.put(type.form(), Collections.unmodifiableMap(byMaterial));
        }
        return Collections.unmodifiableMap(byForm);
    }

    private static DeferredBlock<StorageBlock> create(StorageBlockType type, Material material) {
        DeferredBlock<StorageBlock> block = BLOCKS.register(type.blockPath(material), () -> type.createBlock(material));
        ITEMS.register(type.blockPath(material), () -> new StorageBlockItem(block.get()));
        return block;
    }
}
