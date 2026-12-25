package gregtech.registry;

import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.basic.BasicMachineType;
import gregtech.machine.multiblock.special.BedrockDrillBlock;
import gregtech.machine.multiblock.special.BedrockDrillBlockEntity;
import gregtech.machine.multiblock.special.FusionReactorBlock;
import gregtech.machine.multiblock.special.FusionReactorBlockEntity;
import gregtech.machine.multiblock.special.LightningRodBlock;
import gregtech.machine.multiblock.special.LightningRodBlockEntity;
import gregtech.machine.multiblock.special.LogisticsCoreBlock;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.machine.multiblock.special.VonDaGraaggBlock;
import gregtech.machine.multiblock.special.VonDaGraaggBlockEntity;
import gregtech.recipe.FusionRecipes;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Function;

/** Registers the fusion reactor, the bedrock drill, the lightning rod, the Von da Graagg generator and the logistics core, with the help of {@link GTMultiblocks}. */
public final class SpecialMultiblocks {
    public static final DeferredBlock<FusionReactorBlock> FUSION_REACTOR = main(17198, definition ->
            new FusionReactorBlock(definition, new BasicMachineType("multiblock/" + path(definition), FusionRecipes.FUSION)));
    public static final DeferredBlock<BedrockDrillBlock> BEDROCK_DRILL = main(17999, BedrockDrillBlock::new);
    public static final DeferredBlock<LightningRodBlock> LIGHTNING_ROD = main(17998, LightningRodBlock::new);
    public static final DeferredBlock<VonDaGraaggBlock> VON_DA_GRAAGG = main(17996, VonDaGraaggBlock::new);
    public static final DeferredBlock<LogisticsCoreBlock> LOGISTICS_CORE = main(17997, LogisticsCoreBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionReactorBlockEntity>> FUSION_REACTOR_ENTITY =
            entity("fusion_reactor", FusionReactorBlockEntity::new, FUSION_REACTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BedrockDrillBlockEntity>> BEDROCK_DRILL_ENTITY =
            entity("bedrock_drill", BedrockDrillBlockEntity::new, BEDROCK_DRILL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LightningRodBlockEntity>> LIGHTNING_ROD_ENTITY =
            entity("lightning_rod", LightningRodBlockEntity::new, LIGHTNING_ROD);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VonDaGraaggBlockEntity>> VON_DA_GRAAGG_ENTITY =
            entity("von_da_graagg_generator", VonDaGraaggBlockEntity::new, VON_DA_GRAAGG);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogisticsCoreBlockEntity>> LOGISTICS_CORE_ENTITY =
            entity("logistics_core", LogisticsCoreBlockEntity::new, LOGISTICS_CORE);

    private SpecialMultiblocks() {}

    /** Loading this class registers its blocks. */
    static void load() {
        NeoForge.EVENT_BUS.addListener(VonDaGraaggBlockEntity::onSpawn);
    }

    private static <T extends MachineBlock> DeferredBlock<T> main(int number, Function<MachineDefinition, T> factory) {
        return GTMultiblocks.main(number, SpecialMultiblocks::path, factory);
    }

    private static String path(MachineDefinition definition) {
        return GTMultiblocks.toPath(definition.displayName());
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> entity(
            String path, BlockEntityType.BlockEntitySupplier<T> factory, DeferredBlock<?> block) {
        return GTMultiblocks.BLOCK_ENTITIES.register(path, () -> BlockEntityType.Builder.of(factory, block.get()).build(null));
    }

    static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Like all other recipes, those of the reactor have to be right before somebody plays.
        FusionRecipes.FUSION.prepare();
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FUSION_REACTOR_ENTITY.get(), FusionReactorBlockEntity::automationAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FUSION_REACTOR_ENTITY.get(), FusionReactorBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, FUSION_REACTOR_ENTITY.get(), FusionReactorBlockEntity::energyReceiver);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BEDROCK_DRILL_ENTITY.get(), BedrockDrillBlockEntity::itemAccess);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BEDROCK_DRILL_ENTITY.get(), BedrockDrillBlockEntity::fluidAccess);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, BEDROCK_DRILL_ENTITY.get(), BedrockDrillBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, VON_DA_GRAAGG_ENTITY.get(), VonDaGraaggBlockEntity::energyReceiver);
        event.registerBlockEntity(GTCapabilities.ENERGY_RECEIVER, LOGISTICS_CORE_ENTITY.get(), LogisticsCoreBlockEntity::energyReceiver);
    }
}
