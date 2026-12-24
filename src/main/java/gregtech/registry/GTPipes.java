package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.pipe.ConnectorItem;
import gregtech.pipe.FluidPipeBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.pipe.FluidPipeType;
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
 * Registers a block for every fluid pipe in the exported data: seven sizes of each material.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTPipes {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final Map<FluidPipeType, DeferredBlock<FluidPipeBlock>> FLUID_PIPES = registerFluidPipes();
    private static final Map<MaterialForm, Map<Material, DeferredBlock<FluidPipeBlock>>> FLUID_PIPES_BY_FORM = groupByForm();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipe", () -> BlockEntityType.Builder
                    .of(FluidPipeBlockEntity::new, fluidPipes().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        // As in the original, pipes of hidden materials are left out.
        TABS.register("fluid_pipes", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.fluid_pipes"))
                .icon(() -> fluidPipes().filter(GTPipes::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> fluidPipes()
                        .filter(pipe -> !pipe.get().type().material().hidden()).forEach(output::accept))
                .build());
    }

    private GTPipes() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTPipes::registerCapabilities);
        FluidPipeTicker.register();
    }

    /** All of them, in the original order. */
    public static Stream<DeferredBlock<FluidPipeBlock>> fluidPipes() {
        return FLUID_PIPES.values().stream();
    }

    /** All of them by form, such as {@code pipeTiny}. */
    public static Map<MaterialForm, Map<Material, DeferredBlock<FluidPipeBlock>>> fluidPipesByForm() {
        return FLUID_PIPES_BY_FORM;
    }

    public static Optional<DeferredBlock<FluidPipeBlock>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(FLUID_PIPES_BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    private static Map<FluidPipeType, DeferredBlock<FluidPipeBlock>> registerFluidPipes() {
        Map<FluidPipeType, DeferredBlock<FluidPipeBlock>> pipes = new LinkedHashMap<>();
        MachineDefinitions.ofClass("MultiTileEntityPipeFluid", definition -> true).forEach(definition -> {
            FluidPipeType type = FluidPipeType.of(definition);
            DeferredBlock<FluidPipeBlock> block = BLOCKS.register(type.path(), () -> new FluidPipeBlock(type));
            ITEMS.register(type.path(),
                    () -> new ConnectorItem(block.get(), formOf(type), type.material(), definition.stackSize()));
            pipes.put(type, block);
        });
        return Collections.unmodifiableMap(pipes);
    }

    private static Map<MaterialForm, Map<Material, DeferredBlock<FluidPipeBlock>>> groupByForm() {
        Map<MaterialForm, Map<Material, DeferredBlock<FluidPipeBlock>>> byForm = new LinkedHashMap<>();
        FLUID_PIPES.forEach((type, block) -> byForm
                .computeIfAbsent(formOf(type), form -> new LinkedHashMap<>()).put(type.material(), block));
        return Collections.unmodifiableMap(byForm);
    }

    private static MaterialForm formOf(FluidPipeType type) {
        return MaterialCatalog.get().form(type.size().form());
    }

    private static boolean isTabIcon(DeferredBlock<FluidPipeBlock> pipe) {
        return pipe.get().type().definition().id() == pipe.get().type().definition().creativeTab();
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUID_PIPE_ENTITY.get(), FluidPipeBlockEntity::access);
    }
}
