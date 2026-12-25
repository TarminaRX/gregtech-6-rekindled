package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.MachineDefinitions;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.pipe.ConnectorItem;
import gregtech.wire.redstone.BareRedstoneWireBlock;
import gregtech.wire.redstone.RedstoneWireBlock;
import gregtech.wire.redstone.RedstoneWireBlockEntity;
import gregtech.wire.redstone.RedstoneWireType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Registers the wires that carry redstone: of red alloy, signalum and lumium, each bare and insulated. */
public final class GTRedstoneWires {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private record Wire(RedstoneWireType type, DeferredBlock<RedstoneWireBlock> block) {}

    private static final List<Wire> WIRES = registerWires();
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RedstoneWireBlockEntity>> ENTITY =
            BLOCK_ENTITIES.register("redstone_wire", () -> BlockEntityType.Builder
                    .of(RedstoneWireBlockEntity::new, wires().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    static {
        TABS.register("redstone_wires", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.redstone_wires"))
                .icon(() -> wires().filter(GTRedstoneWires::isTabIcon).findFirst().orElseThrow().toStack())
                .displayItems((parameters, output) -> wires().forEach(output::accept))
                .build());
    }

    private GTRedstoneWires() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
    }

    /** All of them, in the original order. */
    public static Stream<DeferredBlock<RedstoneWireBlock>> wires() {
        return WIRES.stream().map(Wire::block);
    }

    /** They stand in for the thinnest wire and cable of their materials, which carry no electricity. */
    public static Optional<DeferredBlock<RedstoneWireBlock>> find(MaterialForm form, Material material) {
        return WIRES.stream().filter(wire -> wire.type.material() == material && wire.type.form() == form).map(Wire::block).findFirst();
    }

    private static List<Wire> registerWires() {
        List<Wire> wires = new ArrayList<>();
        MachineDefinitions.matching(definition -> definition.originalClass().contains(".MultiTileEntityWireRedstone")).forEach(definition -> {
            RedstoneWireType type = RedstoneWireType.of(definition);
            DeferredBlock<RedstoneWireBlock> block =
                    BLOCKS.register(type.path(), () -> type.insulated() ? new RedstoneWireBlock(type) : new BareRedstoneWireBlock(type));
            ITEMS.register(type.path(), () -> new ConnectorItem(block.get(), type.form(), type.material(), definition.stackSize()));
            wires.add(new Wire(type, block));
        });
        return Collections.unmodifiableList(wires);
    }

    private static boolean isTabIcon(DeferredBlock<RedstoneWireBlock> wire) {
        return wire.get().type().definition().id() == wire.get().type().definition().creativeTab();
    }
}
