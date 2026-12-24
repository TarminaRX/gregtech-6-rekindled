package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.machine.crucible.BasinBlockEntity;
import gregtech.material.Material;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** Draws the metal in a basin, which is always full to just below the rim. */
final class BasinRenderer implements BlockEntityRenderer<BasinBlockEntity> {
    private static final float RIM = 1 / 16F;
    private static final float HEIGHT = 15 / 16F;

    @Override
    public void render(BasinBlockEntity basin, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Material material = basin.displayedMaterial();
        if (material == null) return;
        if (basin.isDisplayedMolten()) MetalSurface.drawMolten(material, RIM, HEIGHT, pose, buffers);
        else MetalSurface.drawSolid(material, RIM, HEIGHT, pose, buffers, light);
    }
}
