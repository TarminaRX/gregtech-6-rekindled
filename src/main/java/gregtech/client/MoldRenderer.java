package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.machine.crucible.MoldBlockEntity;
import gregtech.material.Material;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;

/** Draws the metal in a mold. It shrinks a little when it becomes solid. */
final class MoldRenderer implements BlockEntityRenderer<MoldBlockEntity> {
    private static final float RIM = 1 / 16F;
    /** Just below the squares that are not carved out, so that only the shape is filled. */
    private static final float MOLTEN_HEIGHT = 3 / 16F - 0.005F;
    private static final float SOLID_HEIGHT = 2 / 16F - 0.005F;

    @Override
    public void render(MoldBlockEntity mold, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Material material = mold.displayedMaterial();
        if (material == null) return;
        if (mold.isDisplayedMolten()) MetalSurface.drawMolten(material, RIM, MOLTEN_HEIGHT, pose, buffers);
        else MetalSurface.drawSolid(material, RIM, SOLID_HEIGHT, pose, buffers, light);
    }
}
