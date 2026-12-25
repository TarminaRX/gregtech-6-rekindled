package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.explosive.DynamiteBlock;
import gregtech.block.explosive.DynamiteBlockEntity;
import gregtech.block.explosive.DynamiteItem;
import gregtech.machine.MachineDefinitions;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Registers boomsticks and both kinds of dynamite.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTExplosives {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final int BOOMSTICK_ID = 32_104;
    private static final int DYNAMITE_ID = 32_713;
    private static final int STRONG_DYNAMITE_ID = 32_712;
    private static final Map<Integer, DeferredBlock<DynamiteBlock>> BY_ID = new LinkedHashMap<>();

    static {
        MachineDefinitions.ofClass("MultiTileEntityDynamite", machine -> true).forEach(machine -> {
            String path = machine.displayName().toLowerCase(Locale.ROOT).replace(' ', '_');
            DeferredBlock<DynamiteBlock> stick = BLOCKS.register(path, () -> new DynamiteBlock(machine));
            ITEMS.<Item>register(path, () -> new DynamiteItem(stick.get()));
            BY_ID.put(machine.id(), stick);
        });
    }

    public static final DeferredBlock<DynamiteBlock> BOOMSTICK = BY_ID.get(BOOMSTICK_ID);
    public static final DeferredBlock<DynamiteBlock> DYNAMITE = BY_ID.get(DYNAMITE_ID);
    public static final DeferredBlock<DynamiteBlock> STRONG_DYNAMITE = BY_ID.get(STRONG_DYNAMITE_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DynamiteBlockEntity>> DYNAMITE_ENTITY = BLOCK_ENTITIES.register("dynamite",
            () -> BlockEntityType.Builder.of(DynamiteBlockEntity::new, BY_ID.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private GTExplosives() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(GTExplosives::addToCreativeTab);
    }

    /** By their number in the original. */
    public static Map<Integer, DeferredBlock<DynamiteBlock>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) BY_ID.values().forEach(event::accept);
    }
}
