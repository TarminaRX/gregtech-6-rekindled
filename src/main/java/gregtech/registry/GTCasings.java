package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.MachineCasing;
import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.item.MaterialBlockItem;
import gregtech.item.StorageBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registers one block and its item for every combination of material and {@link MachineCasing}, including cast blocks. */
public final class GTCasings {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<MaterialForm, Map<Material, DeferredBlock<Block>>> BY_FORM = createAll();

    private GTCasings() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    /** All casings, in the original order of the materials. */
    public static Map<MaterialForm, Map<Material, DeferredBlock<Block>>> all() {
        return BY_FORM;
    }

    public static Optional<DeferredBlock<Block>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    private static Map<MaterialForm, Map<Material, DeferredBlock<Block>>> createAll() {
        Map<MaterialForm, Map<Material, DeferredBlock<Block>>> byForm = new LinkedHashMap<>();
        for (MachineCasing casing : MachineCasing.ALL) {
            Map<Material, DeferredBlock<Block>> byMaterial = new LinkedHashMap<>();
            MaterialCatalog.get().materialsWithBlock(casing.form())
                    .forEach(material -> byMaterial.put(material, create(casing, material)));
            byForm.put(casing.form(), Collections.unmodifiableMap(byMaterial));
        }
        return Collections.unmodifiableMap(byForm);
    }

    private static DeferredBlock<Block> create(MachineCasing casing, Material material) {
        String path = casing.isHull() ? ResourceNames.itemPath(casing.form(), material) : StorageBlockType.SOLID.blockPath(material);
        DeferredBlock<Block> block = BLOCKS.register(path, () -> casing.createBlock(material));
        ITEMS.register(path, () -> block.get() instanceof StorageBlock cast
                ? new StorageBlockItem(cast) : new MaterialBlockItem(block.get(), casing.form(), material));
        return block;
    }
}
