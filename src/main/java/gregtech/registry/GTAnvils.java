package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.anvil.AnvilAutomation;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.anvil.AnvilBlockEntity;
import gregtech.block.anvil.AnvilItem;
import gregtech.block.anvil.AnvilType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registers one anvil block for every {@link AnvilType}. */
public final class GTAnvils {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<AnvilType, DeferredBlock<AnvilBlock>> BY_TYPE = createAll();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnvilBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register("anvil", () -> BlockEntityType.Builder
                    .of(AnvilBlockEntity::new, all().stream().map(DeferredBlock::get).toArray(Block[]::new))
                    .build(null));

    private GTAnvils() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register("misc_tool_blocks", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.misc_tool_blocks"))
                .icon(() -> all().iterator().next().toStack())
                .displayItems((parameters, output) -> all().forEach(output::accept))
                .build());
        TABS.register(modBus);
        modBus.addListener(GTAnvils::addCapabilities);
    }

    public static Collection<DeferredBlock<AnvilBlock>> all() {
        return BY_TYPE.values();
    }

    public static Map<AnvilType, DeferredBlock<AnvilBlock>> byType() {
        return BY_TYPE;
    }

    private static void addCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BLOCK_ENTITY.get(), (anvil, side) -> new AnvilAutomation(anvil));
    }

    private static Map<AnvilType, DeferredBlock<AnvilBlock>> createAll() {
        Map<AnvilType, DeferredBlock<AnvilBlock>> blocks = new LinkedHashMap<>();
        for (AnvilType type : AnvilType.ALL) {
            DeferredBlock<AnvilBlock> block = BLOCKS.register(type.path(), () -> new AnvilBlock(type));
            ITEMS.register(type.path(), () -> new AnvilItem(block.get()));
            blocks.put(type, block);
        }
        return Collections.unmodifiableMap(blocks);
    }
}
