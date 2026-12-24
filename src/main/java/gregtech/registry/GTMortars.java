package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.mortar.MortarBlock;
import gregtech.block.mortar.MortarItem;
import gregtech.block.mortar.MortarType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Registers one mortar for every {@link MortarType}. */
public final class GTMortars {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<MortarType, DeferredBlock<MortarBlock>> BY_TYPE = createAll();

    private GTMortars() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(GTMortars::addToCreativeTab);
    }

    public static Collection<DeferredBlock<MortarBlock>> all() {
        return BY_TYPE.values();
    }

    public static DeferredBlock<MortarBlock> get(MortarType type) {
        return BY_TYPE.get(type);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) all().forEach(event::accept);
    }

    private static Map<MortarType, DeferredBlock<MortarBlock>> createAll() {
        Map<MortarType, DeferredBlock<MortarBlock>> blocks = new EnumMap<>(MortarType.class);
        for (MortarType type : MortarType.values()) {
            DeferredBlock<MortarBlock> block = BLOCKS.register(type.path(), () -> new MortarBlock(type));
            ITEMS.register(type.path(), () -> new MortarItem(block.get()));
            blocks.put(type, block);
        }
        return Collections.unmodifiableMap(blocks);
    }
}
