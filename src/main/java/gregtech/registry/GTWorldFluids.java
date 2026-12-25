package gregtech.registry;

import gregtech.GregTech;
import gregtech.fluid.world.FiniteFluidBlock;
import gregtech.fluid.world.FluidSpringBlock;
import gregtech.fluid.world.FluidSpringBlockEntity;
import gregtech.fluid.world.RiverBlock;
import gregtech.fluid.world.SeaBlock;
import gregtech.fluid.world.SwampBlock;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.fluid.world.WorldFluidEvents;
import gregtech.fluid.world.WorldFluidKind;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The blocks of the fluids that lie in the world, and the springs that some of them come from. */
public final class GTWorldFluids {
    /** What springs give in the original. */
    private static final List<String> SPRING_FLUIDS = List.of("watergeothermal", "lava", "liquid_extra_heavy_oil",
            "liquid_heavy_oil", "liquid_medium_oil", "liquid_light_oil", "gas_natural_gas");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    private static final Map<WorldFluidKind, DeferredBlock<WorldFluidBlock>> FLUIDS = registerFluids();
    private static final Map<String, DeferredBlock<FluidSpringBlock>> SPRINGS = registerSprings();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidSpringBlockEntity>> SPRING_ENTITY =
            ENTITIES.register("fluid_spring", () -> BlockEntityType.Builder.of(FluidSpringBlockEntity::new,
                    SPRINGS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private GTWorldFluids() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(GTWorldFluids::addToCreativeTab);
        WorldFluidEvents.register(modBus);
    }

    public static DeferredBlock<WorldFluidBlock> block(WorldFluidKind kind) {
        return FLUIDS.get(kind);
    }

    /** Springs by the original name of the fluid they give. */
    public static Map<String, DeferredBlock<FluidSpringBlock>> springs() {
        return SPRINGS;
    }

    private static Map<WorldFluidKind, DeferredBlock<WorldFluidBlock>> registerFluids() {
        Map<WorldFluidKind, DeferredBlock<WorldFluidBlock>> blocks = new EnumMap<>(WorldFluidKind.class);
        for (WorldFluidKind kind : WorldFluidKind.values()) blocks.put(kind, BLOCKS.register("fluid_block/" + kind.fluidName(), () -> create(kind)));
        return Collections.unmodifiableMap(blocks);
    }

    private static WorldFluidBlock create(WorldFluidKind kind) {
        var fumes = List.of(effect(MobEffects.POISON, 300, 0), effect(MobEffects.CONFUSION, 120, 0));
        // The original has three more effects for oil, but only if other mods add them.
        var oilInTheEyes = List.of(effect(MobEffects.BLINDNESS, 60, 1));
        return switch (kind) {
            case SEA -> new SeaBlock(kind);
            case RIVER -> new RiverBlock(kind);
            case SWAMP -> new SwampBlock(kind);
            case HOT_SPRING -> new FiniteFluidBlock(kind, false,
                    List.of(effect(MobEffects.REGENERATION, 100, 0), effect(MobEffects.DAMAGE_RESISTANCE, 2400, 2)), List.of());
            case EXTRA_HEAVY_OIL, HEAVY_OIL -> new FiniteFluidBlock(kind, true, oilInTheEyes, fumes);
            case MEDIUM_OIL, LIGHT_OIL -> new FiniteFluidBlock(kind, false, oilInTheEyes, fumes);
            case NATURAL_GAS -> new FiniteFluidBlock(kind, false, List.of(), fumes);
        };
    }

    private static Supplier<MobEffectInstance> effect(Holder<MobEffect> effect, int ticks, int level) {
        return () -> new MobEffectInstance(effect, ticks, level);
    }

    private static Map<String, DeferredBlock<FluidSpringBlock>> registerSprings() {
        Map<String, DeferredBlock<FluidSpringBlock>> springs = new LinkedHashMap<>();
        for (String fluid : SPRING_FLUIDS) {
            DeferredBlock<FluidSpringBlock> block = BLOCKS.register("fluid_spring/" + fluid, () -> new FluidSpringBlock(fluid));
            ITEMS.registerSimpleBlockItem(block);
            springs.put(fluid, block);
        }
        return Collections.unmodifiableMap(springs);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) SPRINGS.values().forEach(event::accept);
    }
}
