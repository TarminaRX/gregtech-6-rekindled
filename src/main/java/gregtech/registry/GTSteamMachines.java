package gregtech.registry;

import gregtech.GregTech;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.steam.SteamBoilerBlock;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.machine.steam.SteamEngineBlock;
import gregtech.machine.steam.SteamEngineBlockEntity;
import gregtech.machine.steam.SteamMachineItem;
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

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Registers steam boilers and steam engines of every material in the exported data.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTSteamMachines {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private static final List<DeferredBlock<SteamBoilerBlock>> BOILERS =
            registerAll("MultiTileEntityBoilerTank", "boiler", SteamBoilerBlock::new);
    private static final List<DeferredBlock<SteamEngineBlock>> ENGINES =
            registerAll("MultiTileEntityEngineSteam", "engine", SteamEngineBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamBoilerBlockEntity>> STEAM_BOILER_ENTITY =
            BLOCK_ENTITIES.register("steam_boiler", () -> BlockEntityType.Builder
                    .of(SteamBoilerBlockEntity::new, toArray(BOILERS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamEngineBlockEntity>> STEAM_ENGINE_ENTITY =
            BLOCK_ENTITIES.register("steam_engine", () -> BlockEntityType.Builder
                    .of(SteamEngineBlockEntity::new, toArray(ENGINES)).build(null));

    static {
        registerTab("steam_boilers", BOILERS);
        registerTab("engines", ENGINES);
    }

    private GTSteamMachines() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTSteamMachines::registerCapabilities);
    }

    public static List<DeferredBlock<SteamBoilerBlock>> boilers() {
        return BOILERS;
    }

    public static List<DeferredBlock<SteamEngineBlock>> engines() {
        return ENGINES;
    }

    public static Stream<DeferredBlock<? extends MachineBlock>> all() {
        return Stream.concat(BOILERS.stream(), ENGINES.stream());
    }

    private static <T extends MachineBlock> List<DeferredBlock<T>> registerAll(
            String originalClass, String folder, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.ofClass(originalClass, machine -> true).stream().map(machine -> {
            String path = folder + (isStrong(machine) ? "/steam_strong/" : "/steam/") + machine.materialPath();
            DeferredBlock<T> block = BLOCKS.register(path, () -> factory.apply(machine));
            ITEMS.register(path, () -> new SteamMachineItem(block.get()));
            return block;
        }).toList();
    }

    /** The strong ones have four times the power and are made of thicker parts. */
    public static boolean isStrong(MachineDefinition machine) {
        return machine.displayName().startsWith("Strong ");
    }

    private static void registerTab(String name, List<? extends DeferredBlock<? extends MachineBlock>> blocks) {
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + name))
                .icon(() -> blocks.stream().filter(GTSteamMachines::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> blocks.forEach(output::accept))
                .build());
    }

    private static boolean isTabIcon(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().id() == block.get().definition().creativeTab();
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, STEAM_BOILER_ENTITY.get(), (boiler, side) -> boiler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, STEAM_BOILER_ENTITY.get(), SteamBoilerBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, STEAM_ENGINE_ENTITY.get(), SteamEngineBlockEntity::fluidAccess);
    }
}
