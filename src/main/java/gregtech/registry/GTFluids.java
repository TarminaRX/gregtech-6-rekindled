package gregtech.registry;

import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.fluid.FluidDefinition;
import gregtech.fluid.MaterialFluids;
import gregtech.fluid.StoredFluid;
import gregtech.fluid.world.WorldFluid;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.fluid.world.WorldFluidType;
import gregtech.item.FluidDisplayItem;
import gregtech.material.ReferenceDataLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * All fluids of the original, and the item that shows them. Water and lava are those of vanilla.
 *
 * <p>Amounts are the same as in the original: its "L" is a thousandth of a bucket.
 */
public final class GTFluids {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, GregTech.MOD_ID);

    public static final DeferredItem<FluidDisplayItem> FLUID_DISPLAY = ITEMS.register("fluid_display", FluidDisplayItem::new);

    private static final Map<String, FluidDefinition> DEFINITIONS = loadDefinitions();
    private static final Map<WorldFluidKind, DeferredHolder<Fluid, WorldFluid>> FLOWING = new EnumMap<>(WorldFluidKind.class);
    private static final Map<String, DeferredHolder<Fluid, StoredFluid>> OWN = registerFluids();

    private GTFluids() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TYPES.register(modBus);
        FLUIDS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> MaterialFluids.load());
    }

    /**
     * Looks up a fluid by its name in the original, such as {@code steam} or {@code ic2distilledwater}.
     *
     * @throws IllegalArgumentException if there is none, so that typing errors show up at once
     */
    public static Fluid get(String originalName) {
        DeferredHolder<Fluid, StoredFluid> own = OWN.get(originalName);
        if (own != null) return own.get();
        return switch (originalName) {
            case "water" -> Fluids.WATER;
            case "lava" -> Fluids.LAVA;
            default -> throw new IllegalArgumentException("Unknown fluid: " + originalName);
        };
    }

    /** The original's numbers of a fluid. Works before fluids are registered. */
    public static FluidDefinition definition(String originalName) {
        return DEFINITIONS.get(originalName);
    }

    /** What a fluid of the world is called where it is not a full block. In tanks it is always the one from {@link #get}. */
    public static WorldFluid flowing(WorldFluidKind kind) {
        return FLOWING.get(kind).get();
    }

    /** What the original says about a fluid, or empty if another mod added it. */
    public static Optional<FluidDefinition> definitionOf(Fluid fluid) {
        if (fluid instanceof StoredFluid stored) return Optional.of(stored.definition());
        Fluid source = fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
        if (source == Fluids.WATER) return Optional.of(DEFINITIONS.get("water"));
        if (source == Fluids.LAVA) return Optional.of(DEFINITIONS.get("lava"));
        return Optional.empty();
    }

    /** Whether a fluid is in one of the original's groups, such as {@code ACID}, {@code GAS} or {@code STEAM}. */
    public static boolean is(Fluid fluid, String tag) {
        return definitionOf(fluid).filter(definition -> definition.is(tag)).isPresent();
    }

    /** Whether it is a gas rather than a liquid. Those of other mods are if they are lighter than air. */
    public static boolean isGas(FluidStack fluid) {
        return definitionOf(fluid.getFluid()).map(FluidDefinition::gaseous)
                .orElseGet(() -> !fluid.isEmpty() && fluid.getFluidType().isLighterThanAir());
    }

    /** All fluids that this mod adds. */
    public static Collection<DeferredHolder<Fluid, StoredFluid>> own() {
        return OWN.values();
    }

    private static Map<String, FluidDefinition> loadDefinitions() {
        Map<String, FluidDefinition> definitions = new LinkedHashMap<>();
        ReferenceDataLoader.read("fluids.json", new TypeToken<List<FluidDefinition>>() {})
                .forEach(definition -> definitions.put(definition.name(), definition));
        return Collections.unmodifiableMap(definitions);
    }

    private static Map<String, DeferredHolder<Fluid, StoredFluid>> registerFluids() {
        Map<String, DeferredHolder<Fluid, StoredFluid>> fluids = new LinkedHashMap<>();
        for (FluidDefinition definition : DEFINITIONS.values()) {
            if (!definition.ownedByGregTech()) continue;
            Optional<WorldFluidKind> kind = WorldFluidKind.find(definition.name());
            DeferredHolder<FluidType, FluidType> type = TYPES.register(definition.path(), () -> kind
                    .<FluidType>map(found -> new WorldFluidType(found, propertiesOf(definition))).orElseGet(() -> new FluidType(propertiesOf(definition))));
            fluids.put(definition.name(), FLUIDS.register(definition.path(), () -> kind
                    .<StoredFluid>map(found -> new WorldFluid.Source(found, definition, type)).orElseGet(() -> new StoredFluid(definition, type))));
            kind.ifPresent(found -> FLOWING.put(found, FLUIDS.register("flowing_" + definition.path(), () -> new WorldFluid.Flowing(found, definition, type))));
        }
        return Collections.unmodifiableMap(fluids);
    }

    private static FluidType.Properties propertiesOf(FluidDefinition definition) {
        return FluidType.Properties.create()
                .temperature(definition.temperature())
                .density(definition.density())
                .viscosity(definition.viscosity())
                .lightLevel(definition.luminosity());
    }
}
