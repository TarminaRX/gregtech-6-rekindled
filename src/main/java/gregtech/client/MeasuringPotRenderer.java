package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.machine.tank.MeasuringPotBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Draws the fluid in a measuring pot. As in the original its height does not tell how much there is. */
final class MeasuringPotRenderer implements BlockEntityRenderer<MeasuringPotBlockEntity> {
    private static final float RIM = 5 / 16F;
    private static final float HEIGHT = 7 / 16F;

    @Override
    public void render(MeasuringPotBlockEntity pot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        FluidStack fluid = pot.fluid();
        if (fluid.isEmpty()) return;
        IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
        MetalSurface.draw(look.getStillTexture(fluid), look.getTintColor(fluid), RIM, HEIGHT, pose, buffers, light);
    }
}
