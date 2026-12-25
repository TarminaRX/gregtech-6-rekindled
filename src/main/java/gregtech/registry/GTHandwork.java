package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.handwork.CoinageMoldBlock;
import gregtech.machine.handwork.CoinageMoldBlockEntity;
import gregtech.machine.handwork.DustFunnelBlock;
import gregtech.machine.handwork.DustFunnelBlockEntity;
import gregtech.machine.handwork.GrindstoneBlock;
import gregtech.machine.handwork.GrindstoneBlockEntity;
import gregtech.machine.handwork.HandworkBlock;
import gregtech.machine.handwork.HandworkItem;
import gregtech.machine.handwork.JuicerBlock;
import gregtech.machine.handwork.JuicerBlockEntity;
import gregtech.machine.handwork.SiftingTableBlock;
import gregtech.machine.handwork.SiftingTableBlockEntity;
import gregtech.machine.handwork.VesselBlock;
import gregtech.machine.handwork.VesselBlockEntity;
import gregtech.machine.handwork.VesselKind;
import gregtech.recipe.JuicerRecipes;
import gregtech.recipe.RecipeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Registers the blocks that people work at with their own hands.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTHandwork {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    private static final Map<Integer, DeferredBlock<? extends HandworkBlock>> BY_ID = new LinkedHashMap<>();

    public static final DeferredBlock<JuicerBlock> JUICER = register("MultiTileEntityJuicer", JuicerBlock::new);
    public static final DeferredBlock<GrindstoneBlock> GRINDSTONE = register("MultiTileEntityGrindStone", GrindstoneBlock::new);
    public static final DeferredBlock<SiftingTableBlock> SIFTING_TABLE = register("MultiTileEntitySiftingTable", SiftingTableBlock::new);
    public static final DeferredBlock<DustFunnelBlock> DUST_FUNNEL = register("MultiTileEntityDustFunnel", DustFunnelBlock::new);
    public static final DeferredBlock<CoinageMoldBlock> COINAGE_MOLD = register("MultiTileEntityMoldCoinage", CoinageMoldBlock::new);
    private static final List<DeferredBlock<VesselBlock>> VESSELS = registerVessels();

    /** Soft clay that a furnace turns into a juicer. */
    public static final DeferredItem<Item> CLAY_JUICER = ITEMS.register("clay_juicer", GTClayware.RawClay::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JuicerBlockEntity>> JUICER_ENTITY =
            registerEntity("juicer", JuicerBlockEntity::new, List.of(JUICER));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GrindstoneBlockEntity>> GRINDSTONE_ENTITY =
            registerEntity("grindstone", GrindstoneBlockEntity::new, List.of(GRINDSTONE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SiftingTableBlockEntity>> SIFTING_TABLE_ENTITY =
            registerEntity("sifting_table", SiftingTableBlockEntity::new, List.of(SIFTING_TABLE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DustFunnelBlockEntity>> DUST_FUNNEL_ENTITY =
            registerEntity("dust_funnel", DustFunnelBlockEntity::new, List.of(DUST_FUNNEL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoinageMoldBlockEntity>> COINAGE_MOLD_ENTITY =
            registerEntity("coinage_mold", CoinageMoldBlockEntity::new, List.of(COINAGE_MOLD));
    /** All mixing bowls and bathing pots. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> VESSEL_ENTITY =
            registerEntity("vessel", VesselBlockEntity::new, VESSELS);

    private GTHandwork() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(GTHandwork::registerCapabilities);
        modBus.addListener(GTHandwork::addToCreativeTab);
        // Finds mistakes in the data now. The other recipes belong to machines, which do the same.
        modBus.addListener((FMLCommonSetupEvent event) -> JuicerRecipes.JUICER.prepare());
    }

    /** All blocks, by their number in the original. */
    public static Map<Integer, DeferredBlock<? extends HandworkBlock>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    public static Collection<DeferredBlock<? extends HandworkBlock>> all() {
        return byId().values();
    }

    public static List<DeferredBlock<VesselBlock>> vessels() {
        return VESSELS;
    }

    /** One line of a tooltip, in the colour that its kind has in the original. */
    public static Component line(String key, Object... values) {
        ChatFormatting color = key.startsWith("click") ? ChatFormatting.GOLD
                : key.startsWith("usage") || key.startsWith("recipes") ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY;
        return Component.translatable("tooltip.gregtech.handwork." + key, values).withStyle(color);
    }

    public static Component recipesOf(RecipeMap recipes) {
        return line("recipes", Component.literal(recipes.settings().displayName()).withStyle(ChatFormatting.WHITE));
    }

    private static List<DeferredBlock<VesselBlock>> registerVessels() {
        List<DeferredBlock<VesselBlock>> vessels = new ArrayList<>();
        for (VesselKind kind : VesselKind.values()) {
            for (boolean isTable : new boolean[] {false, true}) {
                vessels.add(register(kind.originalClass(isTable), definition -> new VesselBlock(definition, kind, isTable)));
            }
        }
        return List.copyOf(vessels);
    }

    /** The original has exactly one block of each class. */
    private static <T extends HandworkBlock> DeferredBlock<T> register(String originalClass, Function<MachineDefinition, T> factory) {
        List<MachineDefinition> definitions = MachineDefinitions.ofClass(originalClass, machine -> true);
        if (definitions.size() != 1) throw new IllegalStateException("More than one block of " + originalClass);
        MachineDefinition definition = definitions.getFirst();
        String path = definition.displayName().toLowerCase(Locale.ROOT).replace(' ', '_');
        DeferredBlock<T> block = BLOCKS.register(path, () -> factory.apply(definition));
        ITEMS.register(path, () -> new HandworkItem(block.get()));
        BY_ID.put(definition.id(), block);
        return block;
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> registerEntity(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, List<? extends DeferredBlock<?>> blocks) {
        return BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(factory, blocks.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) return;
        BY_ID.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.naturalOrder())).forEach(entry -> event.accept(entry.getValue()));
        event.accept(CLAY_JUICER);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VESSEL_ENTITY.get(), VesselBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SIFTING_TABLE_ENTITY.get(), SiftingTableBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DUST_FUNNEL_ENTITY.get(), DustFunnelBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, COINAGE_MOLD_ENTITY.get(), CoinageMoldBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, VESSEL_ENTITY.get(), (vessel, side) -> vessel.tanks());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, JUICER_ENTITY.get(), (juicer, side) -> juicer.tanks());
    }
}
