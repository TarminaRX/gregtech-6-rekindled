package gregtech.client;

import gregtech.GregTech;
import gregtech.block.building.BuildingKind;
import gregtech.block.building.OwnedFoamBlock;
import gregtech.block.building.OwnedFoamBlockEntity;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTScaffolds;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.HashMap;
import java.util.Map;

/** Gives building blocks, panels, scaffolds and ropes their colours, and used cans their look. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class BuildingRendering {
    private static final int OPAQUE = 0xFF000000;

    private BuildingRendering() {}

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        colors().forEach((block, color) -> event.register((state, level, pos, layer) -> color, block));
        event.register((state, level, pos, layer) -> level != null && pos != null && level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity foam
                ? OPAQUE | BuildingKind.rgb(foam.color()) : -1, GTBuildingBlocks.OWNED_FOAM.get());
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        colors().forEach((block, color) -> event.register((stack, layer) -> color, block));
        event.register((stack, layer) -> OPAQUE | OwnedFoamBlock.colorOf(stack), GTBuildingBlocks.OWNED_FOAM.get());
        GTBuildingBlocks.panels().values().forEach(panel -> {
            int color = OPAQUE | BuildingKind.rgb(panel.get().color());
            event.register((stack, layer) -> color, panel.get());
        });
    }

    /** Everything whose block alone decides. */
    private static Map<Block, Integer> colors() {
        Map<Block, Integer> colors = new HashMap<>();
        GTBuildingBlocks.colored().forEach(block -> colors.put(block.get(), OPAQUE | BuildingKind.rgb(block.get().color())));
        GTScaffolds.scaffolds().forEach(block -> colors.put(block.get(), OPAQUE | block.get().color()));
        GTScaffolds.ropes().values().forEach(rope -> colors.put(rope.get(), OPAQUE | rope.get().color()));
        return colors;
    }

    @SubscribeEvent
    static void addItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> GTBuildingBlocks.cans().values().forEach(can -> ItemProperties.register(can.get(), GregTech.id("used"),
                (stack, level, holder, seed) -> stack.has(GTBuildingBlocks.SPRAY_LEFT) ? 1 : 0)));
    }
}
