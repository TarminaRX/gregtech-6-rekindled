package gregtech.registry;

import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.tank.LargeCrucibleBlock;
import gregtech.machine.multiblock.tank.LargeCrucibleBlockEntity;
import gregtech.machine.multiblock.tank.LargeTankBlock;
import gregtech.machine.multiblock.tank.LargeTankBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;
import java.util.function.Function;

/** Registers large tanks and large crucibles, with the help of {@link GTMultiblocks}. */
public final class LargeTanks {
    private static final String TANK = " Tank Main Valve";
    private static final String CRUCIBLE = " Crucible";

    /** Those of wood and metal, small ones first. */
    private static final List<DeferredBlock<LargeTankBlock>> TANKS = register("MultiTileEntityTank", LargeTanks::tankPath, LargeTankBlock::new);
    private static final List<DeferredBlock<LargeCrucibleBlock>> CRUCIBLES =
            register("MultiTileEntityCrucible", definition -> path("Large ", CRUCIBLE, "large_crucible", definition), LargeCrucibleBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeTankBlockEntity>> TANK_ENTITY =
            GTMultiblocks.BLOCK_ENTITIES.register("large_tank", () -> BlockEntityType.Builder
                    .of(LargeTankBlockEntity::new, toArray(TANKS)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeCrucibleBlockEntity>> CRUCIBLE_ENTITY =
            GTMultiblocks.BLOCK_ENTITIES.register("large_crucible", () -> BlockEntityType.Builder
                    .of(LargeCrucibleBlockEntity::new, toArray(CRUCIBLES)).build(null));

    private LargeTanks() {}

    /** Loading this class registers its blocks. */
    static void load() {}

    public static List<DeferredBlock<LargeTankBlock>> tanks() {
        return TANKS;
    }

    public static List<DeferredBlock<LargeCrucibleBlock>> crucibles() {
        return CRUCIBLES;
    }

    private static <T extends MultiblockMainBlock> List<DeferredBlock<T>> register(
            String originalClass, Function<MachineDefinition, String> path, Function<MachineDefinition, T> factory) {
        return MachineDefinitions.matching(machine -> machine.originalClass().contains(".multiblocks." + originalClass)).stream()
                .map(machine -> GTMultiblocks.main(machine.id(), path, factory)).toList();
    }

    /** Such as {@code small_tank/wood}, {@code small_dense_tank/invar} and {@code large_tank/titanium}. */
    private static String tankPath(MachineDefinition definition) {
        String name = definition.displayName();
        // The one of wood does not say that it is small.
        String size = name.startsWith("Large ") ? "Large " : name.startsWith("Small ") ? "Small " : "";
        String kind = size.equals("Large ") ? "large" : "small";
        return name.startsWith(size + "Dense ") ? path(size + "Dense ", TANK, kind + "_dense_tank", definition)
                : path(size, TANK, kind + "_tank", definition);
    }

    private static String path(String before, String after, String kind, MachineDefinition definition) {
        String name = definition.displayName();
        return kind + "/" + GTMultiblocks.toPath(name.substring(before.length(), name.length() - after.length()));
    }

    private static Block[] toArray(List<? extends DeferredBlock<?>> blocks) {
        return blocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK_ENTITY.get(), LargeTankBlockEntity::fluidAccess);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRUCIBLE_ENTITY.get(), LargeCrucibleBlockEntity::itemAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, CRUCIBLE_ENTITY.get(), (crucible, side) -> crucible.interior());
    }
}
