package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.building.ClimbableItem;
import gregtech.block.building.RopeBlock;
import gregtech.block.building.ScaffoldBlock;
import gregtech.block.building.ScaffoldBlockEntity;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Registers what one climbs on: scaffolds of sixty materials and six kinds of rope. Blocks of a stage are in {@link GTBuildingBlocks}. */
public final class GTScaffolds {
    /** The names that the original gives the ropes, by their numbers. */
    private static final Map<Integer, String> ROPE_MATERIALS = Map.of(
            32_011, "hemp", 32_012, "silk", 32_013, "grass", 32_108, "vine", 32_014, "plastic", 32_112, "steel");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    private static final List<DeferredBlock<ScaffoldBlock>> SCAFFOLDS = registerScaffolds();
    private static final Map<Integer, DeferredBlock<RopeBlock>> ROPES = registerRopes();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScaffoldBlockEntity>> SCAFFOLD_ENTITY =
            BLOCK_ENTITIES.register("scaffold", () -> BlockEntityType.Builder
                    .of(ScaffoldBlockEntity::new, SCAFFOLDS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private GTScaffolds() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    /** In the order of the original. */
    public static List<DeferredBlock<ScaffoldBlock>> scaffolds() {
        return SCAFFOLDS;
    }

    /** By their numbers in the original. */
    public static Map<Integer, DeferredBlock<RopeBlock>> ropes() {
        return ROPES;
    }

    static Map<Integer, DeferredBlock<? extends Block>> byId() {
        Map<Integer, DeferredBlock<? extends Block>> blocks = new HashMap<>(ROPES);
        SCAFFOLDS.forEach(block -> blocks.put(block.get().definition().id(), block));
        return blocks;
    }

    private static List<DeferredBlock<ScaffoldBlock>> registerScaffolds() {
        List<DeferredBlock<ScaffoldBlock>> blocks = new ArrayList<>();
        for (MachineDefinition definition : MachineDefinitions.ofClass("MultiTileEntityScaffold", machine -> true)) {
            String path = "scaffold/" + ResourceNames.toSnakeCase(definition.parameters().getString("gt.material").replace("AnyTungsten", "Tungsten"));
            DeferredBlock<ScaffoldBlock> block = BLOCKS.register(path, () -> new ScaffoldBlock(definition));
            ITEMS.register(path, () -> ClimbableItem.of(block.get()));
            blocks.add(block);
        }
        return Collections.unmodifiableList(blocks);
    }

    private static Map<Integer, DeferredBlock<RopeBlock>> registerRopes() {
        Map<Integer, DeferredBlock<RopeBlock>> blocks = new LinkedHashMap<>();
        for (MachineDefinition definition : MachineDefinitions.ofClass("MultiTileEntityRope", machine -> true)) {
            String path = "rope/" + ROPE_MATERIALS.get(definition.id());
            DeferredBlock<RopeBlock> block = BLOCKS.register(path, () -> new RopeBlock(definition));
            ITEMS.register(path, () -> ClimbableItem.of(block.get()));
            blocks.put(definition.id(), block);
        }
        return Collections.unmodifiableMap(blocks);
    }

    static Stream<DeferredBlock<? extends Block>> stream() {
        return Stream.concat(SCAFFOLDS.stream(), ROPES.values().stream());
    }
}
