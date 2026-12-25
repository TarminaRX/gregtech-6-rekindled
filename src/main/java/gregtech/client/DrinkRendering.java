package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.GregTech;
import gregtech.machine.tank.small.SmallContainerBlock;
import gregtech.machine.tank.small.SmallContainerBlockEntity;
import gregtech.machine.tank.small.SmallContainerKind;
import gregtech.registry.GTExplosives;
import gregtech.registry.GTSmallTanks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.function.BiConsumer;

/** Colours small containers, nozzles and dynamite, and shows what is in cups and jugs. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class DrinkRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private DrinkRendering() {}

    @SubscribeEvent
    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTSmallTanks.CONTAINER_ENTITY.get(), context -> new Surface());
    }

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTSmallTanks.containers().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
        GTSmallTanks.nozzles().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
        GTExplosives.byId().values().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
    }

    /** As in the original its height does not tell how much there is. */
    private static final class Surface implements BlockEntityRenderer<SmallContainerBlockEntity> {
        private static final float RIM = 6 / 16F;
        private static final float IN_CUP = 4 / 16F;
        private static final float IN_JUG = 13 / 16F;

        @Override
        public void render(SmallContainerBlockEntity container, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            FluidStack fluid = container.fluid();
            SmallContainerKind kind = ((SmallContainerBlock) container.getBlockState().getBlock()).kind();
            if (fluid.isEmpty() || kind != SmallContainerKind.CUP && kind != SmallContainerKind.JUG) return;
            IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
            MetalSurface.draw(look.getStillTexture(fluid), look.getTintColor(fluid), RIM, kind == SmallContainerKind.CUP ? IN_CUP : IN_JUG, pose, buffers, light);
        }
    }
}
