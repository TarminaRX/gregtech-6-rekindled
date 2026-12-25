package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricConverterBlock;
import gregtech.machine.electric.ElectricEngineBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Registers the machines that run on Redstone Flux, and the dynamos that make it. They are the same blocks as the electric ones
 * and share their block entities, see {@link GTElectric}.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTFluxMachines {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    private static final Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> CONVERTERS = registerConverters();
    private static final List<DeferredBlock<ElectricEngineBlock>> ENGINES =
            GTElectric.registerAll(BLOCKS, ITEMS, "MultiTileEntityEngineFlux", "flux_engine/", ElectricEngineBlock::new);

    private GTFluxMachines() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(GTFluxMachines::addToCreativeTab);
    }

    /** All five of a kind, from the weakest to the strongest. */
    public static List<DeferredBlock<ElectricConverterBlock>> converters(ConverterKind kind) {
        return CONVERTERS.get(kind);
    }

    public static Stream<DeferredBlock<ElectricConverterBlock>> converters() {
        return CONVERTERS.values().stream().flatMap(List::stream);
    }

    public static List<DeferredBlock<ElectricEngineBlock>> engines() {
        return ENGINES;
    }

    public static Stream<DeferredBlock<? extends MachineBlock>> machines() {
        return Stream.concat(converters(), ENGINES.stream());
    }

    private static Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> registerConverters() {
        Map<ConverterKind, List<DeferredBlock<ElectricConverterBlock>>> converters = new EnumMap<>(ConverterKind.class);
        for (ConverterKind kind : ConverterKind.FLUX) {
            converters.put(kind, GTElectric.registerAll(BLOCKS, ITEMS, kind.originalClass(), kind.folder(), machine -> GTElectric.createConverter(kind, machine)));
        }
        return Collections.unmodifiableMap(converters);
    }

    /** They share the tabs of the electric ones. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        String tab = event.getTabKey().location().getPath();
        if (!event.getTabKey().location().getNamespace().equals(GregTech.MOD_ID)) return;
        CONVERTERS.forEach((kind, blocks) -> {
            if (tab.equals(kind.path().substring("flux_".length()) + "s")) blocks.forEach(event::accept);
        });
        if (tab.equals("engines")) ENGINES.forEach(event::accept);
    }
}
