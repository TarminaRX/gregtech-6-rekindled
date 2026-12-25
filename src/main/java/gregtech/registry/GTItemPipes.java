package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.pipe.ConnectorItem;
import gregtech.pipe.item.ItemPipeBlock;
import gregtech.pipe.item.ItemPipeBlockEntity;
import gregtech.pipe.item.ItemPipeTicker;
import gregtech.pipe.item.ItemPipeType;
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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Registers a block for every item pipe in the exported data: three sizes of each material, and the same with rings.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTItemPipes {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<ItemPipeType, DeferredBlock<ItemPipeBlock>> PIPES = registerPipes();
    private static final Map<MaterialForm, Map<Material, DeferredBlock<ItemPipeBlock>>> BY_FORM = groupByForm();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemPipeBlockEntity>> ENTITY =
            BLOCK_ENTITIES.register("item_pipe", () -> BlockEntityType.Builder
                    .of(ItemPipeBlockEntity::new, pipes().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        // As in the original, pipes of hidden materials are left out.
        TABS.register("item_pipes", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.item_pipes"))
                .icon(() -> pipes().filter(GTItemPipes::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> pipes()
                        .filter(pipe -> !pipe.get().type().material().hidden()).forEach(output::accept))
                .build());
    }

    private GTItemPipes() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTItemPipes::registerCapabilities);
        ItemPipeTicker.register();
    }

    /** All of them, in the original order. */
    public static Stream<DeferredBlock<ItemPipeBlock>> pipes() {
        return PIPES.values().stream();
    }

    /** All of them by form, such as {@code pipeMedium}. */
    public static Map<MaterialForm, Map<Material, DeferredBlock<ItemPipeBlock>>> byForm() {
        return BY_FORM;
    }

    public static Optional<DeferredBlock<ItemPipeBlock>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    private static Map<ItemPipeType, DeferredBlock<ItemPipeBlock>> registerPipes() {
        Map<ItemPipeType, DeferredBlock<ItemPipeBlock>> pipes = new LinkedHashMap<>();
        for (MachineDefinition definition : MachineDefinitions.ofClass("MultiTileEntityPipeItem", definition -> true)) {
            ItemPipeType type = ItemPipeType.of(definition);
            DeferredBlock<ItemPipeBlock> block = BLOCKS.register(type.path(), () -> new ItemPipeBlock(type));
            ITEMS.register(type.path(), () -> new ConnectorItem(block.get(), type.form(), type.material(), definition.stackSize()));
            pipes.put(type, block);
        }
        return Collections.unmodifiableMap(pipes);
    }

    private static Map<MaterialForm, Map<Material, DeferredBlock<ItemPipeBlock>>> groupByForm() {
        Map<MaterialForm, Map<Material, DeferredBlock<ItemPipeBlock>>> byForm = new LinkedHashMap<>();
        PIPES.forEach((type, block) -> byForm.computeIfAbsent(type.form(), form -> new LinkedHashMap<>()).put(type.material(), block));
        return Collections.unmodifiableMap(byForm);
    }

    private static boolean isTabIcon(DeferredBlock<ItemPipeBlock> pipe) {
        return pipe.get().type().definition().id() == pipe.get().type().definition().creativeTab();
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENTITY.get(), ItemPipeBlockEntity::access);
    }
}
