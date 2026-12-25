package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.tank.cell.CellBlock;
import gregtech.machine.tank.cell.CellBlockEntity;
import gregtech.machine.tank.cell.CellItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registers capsule cells, which hold a bucket of nearly anything.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTCells {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    private static final Map<Integer, DeferredBlock<CellBlock>> BY_ID = new LinkedHashMap<>();
    private static final Map<Material, DeferredBlock<CellBlock>> BY_MATERIAL = new LinkedHashMap<>();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CellBlockEntity>> CELL_ENTITY = BLOCK_ENTITIES.register("cell",
            () -> BlockEntityType.Builder.of(CellBlockEntity::new, BY_ID.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        MachineDefinitions.ofClass("MultiTileEntityCell", machine -> true).forEach(machine -> {
            String path = "cell/" + machine.materialPath();
            DeferredBlock<CellBlock> cell = BLOCKS.register(path, () -> new CellBlock(machine));
            ITEMS.<Item>register(path, () -> new CellItem(cell.get()));
            BY_ID.put(machine.id(), cell);
            BY_MATERIAL.put(MaterialCatalog.get().material(machine.parameters().getString("gt.material")), cell);
        });
    }

    private GTCells() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(GTCells::registerCapabilities);
        modBus.addListener(GTCells::addToCreativeTab);
    }

    /** All of them, by their number in the original. */
    public static Map<Integer, DeferredBlock<CellBlock>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    public static Map<Material, DeferredBlock<CellBlock>> byMaterial() {
        return Collections.unmodifiableMap(BY_MATERIAL);
    }

    public static Optional<DeferredBlock<CellBlock>> find(MaterialForm form, Material material) {
        return form.name().equals(CellItem.FORM) ? Optional.ofNullable(BY_MATERIAL.get(material)) : Optional.empty();
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) BY_ID.values().forEach(event::accept);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        BY_ID.values().forEach(cell -> event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> CellItem.fluidAccess(stack), cell));
    }
}
