package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.GregTech;
import gregtech.machine.crucible.CrucibleBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws the surface of what is in a crucible. It rises as the crucible fills up. */
final class CrucibleRenderer implements BlockEntityRenderer<CrucibleBlockEntity> {
    private static final ResourceLocation SOLID = GregTech.id("block/machine/crucible/solid");
    private static final int DARK_GRAY = 0xFF404040;
    /** Slightly inside the walls, so that the edges do not flicker. */
    private static final float RIM = 1.9F / 16;
    private static final float BOTTOM = 2 / 16F;
    /** A full crucible is filled up to just below the rim. */
    private static final float LEVELS_PER_BLOCK = 292.571428F;

    @Override
    public void render(CrucibleBlockEntity crucible, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (crucible.displayedLevel() == 0) return;
        float height = BOTTOM + crucible.displayedLevel() / LEVELS_PER_BLOCK;
        if (crucible.displayedMaterial() != null) {
            MetalSurface.drawMolten(crucible.displayedMaterial(), RIM, height, pose, buffers);
        } else {
            MetalSurface.draw(SOLID, DARK_GRAY, RIM, height, pose, buffers, light);
        }
    }
}
