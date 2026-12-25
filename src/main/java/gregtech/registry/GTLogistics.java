package gregtech.registry;

import gregtech.GregTech;
import gregtech.cover.Cover;
import gregtech.logistics.DrumContents;
import gregtech.logistics.LogisticsCovers;
import gregtech.logistics.LogisticsDrumBlock;
import gregtech.logistics.LogisticsDrumBlockEntity;
import gregtech.logistics.LogisticsDrumItem;
import gregtech.logistics.LogisticsWireBlock;
import gregtech.logistics.LogisticsWireBlockEntity;
import gregtech.logistics.LogisticsWireItem;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Registers what a logistics network consists of: its wire, its drum and its covers. The core is a large machine.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTLogistics {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    public static final DeferredBlock<LogisticsWireBlock> WIRE = BLOCKS.register("logistics_wire", () -> new LogisticsWireBlock(only("MultiTileEntityWireLogistics")));
    public static final DeferredBlock<LogisticsDrumBlock> DRUM = BLOCKS.register("logistics_tank", () -> new LogisticsDrumBlock(only("MultiTileEntityBarrelLogistics")));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogisticsWireBlockEntity>> WIRE_ENTITY =
            BLOCK_ENTITIES.register("logistics_wire", () -> BlockEntityType.Builder.of(LogisticsWireBlockEntity::new, WIRE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogisticsDrumBlockEntity>> DRUM_ENTITY =
            BLOCK_ENTITIES.register("logistics_tank", () -> BlockEntityType.Builder.of(LogisticsDrumBlockEntity::new, DRUM.get()).build(null));

    /** What is in a logistics drum, or was. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DrumContents>> DRUM_CONTENTS =
            COMPONENTS.registerComponentType("logistics_tank_contents", builder -> builder.persistent(DrumContents.CODEC).networkSynchronized(DrumContents.STREAM_CODEC));

    private static final Map<LogisticsCovers.Entry, DeferredItem<Item>> COVERS = registerCovers();

    static {
        ITEMS.register("logistics_wire", () -> new LogisticsWireItem(WIRE.get()));
        ITEMS.register("logistics_tank", () -> new LogisticsDrumItem(DRUM.get()));
        // Logistics mass storage joins this one as well.
        TABS.register("logistics", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.logistics"))
                .icon(SpecialMultiblocks.LOGISTICS_CORE::toStack)
                .displayItems((parameters, output) -> {
                    output.accept(SpecialMultiblocks.LOGISTICS_CORE);
                    output.accept(WIRE);
                    output.accept(DRUM);
                }).build());
    }

    private GTLogistics() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTLogistics::registerCapabilities);
        modBus.addListener(GTLogistics::addToCreativeTab);
    }

    /** The covers of a network, in the original order. */
    public static Map<LogisticsCovers.Entry, DeferredItem<Item>> covers() {
        return COVERS;
    }

    /** Tells {@link GTCovers} what the items do on a block. */
    static void addCoversTo(Map<Item, Cover> covers) {
        COVERS.forEach((entry, item) -> covers.put(item.get(), entry.cover().get()));
    }

    /** Wire and drum, by their number in the original. */
    public static Map<Integer, DeferredBlock<?>> byId() {
        return Map.of(WIRE.get().definition().id(), WIRE, DRUM.get().definition().id(), DRUM);
    }

    private static MachineDefinition only(String originalClass) {
        List<MachineDefinition> all = MachineDefinitions.ofClass(originalClass, definition -> true);
        if (all.size() != 1) throw new IllegalStateException("Not one " + originalClass + " but " + all.size());
        return all.getFirst();
    }

    private static Map<LogisticsCovers.Entry, DeferredItem<Item>> registerCovers() {
        Map<LogisticsCovers.Entry, DeferredItem<Item>> covers = new LinkedHashMap<>();
        Stream.concat(LogisticsCovers.DISPLAYS.stream(), LogisticsCovers.BUSES.stream())
                .forEach(entry -> covers.put(entry, ITEMS.register("cover/logistics/" + entry.path(), CoverItem::new)));
        return Collections.unmodifiableMap(covers);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("technology"))) COVERS.values().forEach(event::accept);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, DRUM_ENTITY.get(), (drum, side) -> drum.tank());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> LogisticsDrumItem.fluidAccess(stack), DRUM);
    }

    private static final class CoverItem extends Item {
        CoverItem() {
            super(new Properties());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.gregtech.logistics.cover").withStyle(ChatFormatting.GRAY));
        }
    }
}
