package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.basic.BasicMachineType;
import gregtech.machine.multiblock.LargeMachineBlock;
import gregtech.machine.multiblock.LargeMachineBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.recipe.AutoclaveRecipes;
import gregtech.recipe.BathRecipes;
import gregtech.recipe.CentrifugeRecipes;
import gregtech.recipe.CoagulatorRecipes;
import gregtech.recipe.CokeOvenRecipes;
import gregtech.recipe.CrusherRecipes;
import gregtech.recipe.CryoDistillationTowerRecipes;
import gregtech.recipe.DistillationTowerRecipes;
import gregtech.recipe.ElectrolyzerRecipes;
import gregtech.recipe.FermenterRecipes;
import gregtech.recipe.ImplosionRecipes;
import gregtech.recipe.MatterFabricatorRecipes;
import gregtech.recipe.MixerRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.ShredderRecipes;
import gregtech.recipe.SluiceRecipes;
import gregtech.recipe.SqueezerRecipes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers the parts of large machines and the main blocks that run them.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTMultiblocks {
    private static final String PART_CLASS = "MultiTileEntityMultiBlockPart";
    /** The original shows the distillation tower on the tab for everything here. */
    private static final int TAB_ICON = 17101;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** By their numbers in the original. */
    private static final Map<Integer, DeferredBlock<MultiblockPartBlock>> PARTS = new TreeMap<>();
    private static final Map<Integer, DeferredBlock<? extends MachineBlock>> MAINS = new TreeMap<>();

    static {
        MachineDefinitions.ofClass(PART_CLASS, part -> true)
                .forEach(part -> PARTS.put(part.id(), register(partPath(part.displayName()), part, MultiblockPartBlock::new)));
    }

    /** Large machines with recipes, by the number of their main block. A new one only needs a line here. */
    private static final List<DeferredBlock<LargeMachineBlock>> LARGE_MACHINES = List.of(
            largeMachine(17000, CokeOvenRecipes.COKE_OVEN),
            largeMachine(17100, CentrifugeRecipes.CENTRIFUGE),
            largeMachine(17101, DistillationTowerRecipes.DISTILLATION_TOWER),
            largeMachine(17102, MixerRecipes.MIXER),
            largeMachine(17103, ElectrolyzerRecipes.ELECTROLYZER),
            largeMachine(17104, BathRecipes.BATH),
            largeMachine(17105, CoagulatorRecipes.COAGULATOR),
            largeMachine(17106, GTMachines.FURNACE),
            largeMachine(17107, SluiceRecipes.SLUICE),
            largeMachine(17108, CrusherRecipes.CRUSHER),
            largeMachine(17109, ShredderRecipes.SHREDDER),
            largeMachine(17110, ImplosionRecipes.IMPLOSION),
            largeMachine(17111, CryoDistillationTowerRecipes.CRYO_DISTILLATION_TOWER),
            largeMachine(17112, AutoclaveRecipes.AUTOCLAVE),
            largeMachine(17113, FermenterRecipes.FERMENTER),
            largeMachine(17114, SqueezerRecipes.SQUEEZER),
            largeMachine(17199, MatterFabricatorRecipes.MATTER_FABRICATOR));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockPartBlockEntity>> PART_ENTITY =
            BLOCK_ENTITIES.register("multiblock_part", () -> BlockEntityType.Builder
                    .of(MultiblockPartBlockEntity::new, toArray(PARTS.values())).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeMachineBlockEntity>> LARGE_MACHINE_ENTITY =
            BLOCK_ENTITIES.register("large_machine", () -> BlockEntityType.Builder
                    .of(LargeMachineBlockEntity::new, toArray(LARGE_MACHINES)).build(null));

    static {
        TABS.register("multiblocks", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.multiblocks"))
                .icon(() -> MAINS.get(TAB_ICON).toStack())
                .displayItems((parameters, output) -> all().forEach(output::accept))
                .build());
    }

    private GTMultiblocks() {}

    public static void register(IEventBus modBus) {
        LargePowerMachines.load();
        LargeTanks.load();
        SpecialMultiblocks.load();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTMultiblocks::registerCapabilities);
        modBus.addListener((FMLCommonSetupEvent event) -> LARGE_MACHINES.forEach(machine -> machine.get().type().recipes().prepare()));
    }

    /** All parts by their numbers in the original. */
    public static Map<Integer, DeferredBlock<MultiblockPartBlock>> parts() {
        return Collections.unmodifiableMap(PARTS);
    }

    /** @param number in the original, such as 18102 */
    public static MultiblockPartBlock part(int number) {
        DeferredBlock<MultiblockPartBlock> part = PARTS.get(number);
        if (part == null) throw new IllegalArgumentException("Not a part of a large machine: " + number);
        return part.get();
    }

    /** All main blocks there are, by their numbers in the original. */
    public static Map<Integer, DeferredBlock<? extends MachineBlock>> mains() {
        return Collections.unmodifiableMap(MAINS);
    }

    public static List<DeferredBlock<LargeMachineBlock>> largeMachines() {
        return LARGE_MACHINES;
    }

    /** Main blocks and then parts, in the original order. */
    public static Stream<DeferredBlock<? extends Block>> all() {
        return Stream.concat(MAINS.values().stream(), PARTS.values().stream());
    }

    /** A main block that is the only one of its kind. */
    private static DeferredBlock<LargeMachineBlock> largeMachine(int number, RecipeMap recipes) {
        return main(number, definition -> toPath(definition.displayName()), definition ->
                new LargeMachineBlock(definition, new BasicMachineType("multiblock/" + toPath(definition.displayName()), recipes)));
    }

    /**
     * Registers any main block, and gives it its place in the creative tab.
     *
     * @param path what comes after {@code multiblock/}
     */
    static <T extends MachineBlock> DeferredBlock<T> main(
            int number, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        MachineDefinition definition = MachineDefinitions.matching(machine -> machine.id() == number).getFirst();
        DeferredBlock<T> block = register("multiblock/" + path.apply(definition), definition, factory);
        MAINS.put(number, block);
        return block;
    }

    private static <T extends Block> DeferredBlock<T> register(String path, MachineDefinition definition, Function<MachineDefinition, T> factory) {
        DeferredBlock<T> block = BLOCKS.register(path, () -> factory.apply(definition));
        ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(definition.stackSize())));
        return block;
    }

    private static String partPath(String name) {
        return material("Dense ", " Wall", name).map(material -> "dense_wall/" + material)
                .or(() -> material("", " Wall", name).map(material -> "wall/" + material))
                .or(() -> material("Large ", " Coil", name).map(material -> "large_coil/" + material))
                .orElseGet(() -> "multiblock_part/" + toPath(name));
    }

    private static Optional<String> material(String before, String after, String name) {
        return name.startsWith(before) && name.endsWith(after)
                ? Optional.of(toPath(name.substring(before.length(), name.length() - after.length()))) : Optional.empty();
    }

    static String toPath(String name) {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    private static Block[] toArray(Collection<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PART_ENTITY.get(), MultiblockPartBlockEntity::items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PART_ENTITY.get(), MultiblockPartBlockEntity::fluids);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, PART_ENTITY.get(), MultiblockPartBlockEntity::energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LARGE_MACHINE_ENTITY.get(), LargeMachineBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, LARGE_MACHINE_ENTITY.get(), LargeMachineBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, LARGE_MACHINE_ENTITY.get(), LargeMachineBlockEntity::energyReceiver);
        LargePowerMachines.registerCapabilities(event);
        LargeTanks.registerCapabilities(event);
        SpecialMultiblocks.registerCapabilities(event);
    }
}
