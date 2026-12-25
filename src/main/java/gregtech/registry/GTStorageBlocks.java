package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.EmptyCrateBlock;
import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.item.FuelBlockItem;
import gregtech.item.StorageBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Registers one block and its item for every combination of material and {@link StorageBlockType}, crates included.
 *
 * <p>The original also has blocks of its own for iron, gold, diamond and five more, but turns them into those of vanilla
 * wherever it can. They do not exist here.
 */
public final class GTStorageBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<MaterialForm, Map<Material, DeferredBlock<StorageBlock>>> BY_FORM = createAll();

    /** The empty crates' damage value among the planks of the original. */
    static final int EMPTY_CRATE_META = 11;
    private static final int PLANKS_FUEL = 300;
    public static final DeferredBlock<EmptyCrateBlock> EMPTY_CRATE = createEmptyCrate("empty_crate", false);
    public static final DeferredBlock<EmptyCrateBlock> FIREPROOF_EMPTY_CRATE = createEmptyCrate("fireproof_empty_crate", true);

    private GTStorageBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(GTStorageBlocks::addToWoodTab);
    }

    /** The original has them next to its planks. */
    private static void addToWoodTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("trees"))) return;
        event.accept(EMPTY_CRATE);
        event.accept(FIREPROOF_EMPTY_CRATE);
    }

    private static DeferredBlock<EmptyCrateBlock> createEmptyCrate(String name, boolean isFireproof) {
        DeferredBlock<EmptyCrateBlock> crate = BLOCKS.register(name, () -> new EmptyCrateBlock(isFireproof));
        ITEMS.register(name, () -> new FuelBlockItem(crate.get(), PLANKS_FUEL));
        return crate;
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
            MaterialCatalog.get().materialsWithBlock(type.form())
                    .filter(material -> !MaterialItemLookup.isVanilla(type.form(), material))
                    .forEach(material -> byMaterial.put(material, create(type, material)));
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
