package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.GregTech;
import gregtech.machine.handwork.Surface;
import gregtech.material.Material;
import gregtech.material.MatterState;
import gregtech.material.ResourceNames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

/** Draws fluids and heaps of dust or soil in the blocks for work by hand. */
final class SurfaceDrawing {
    private static final int OPAQUE = 0xFF000000;
    private static final int GREY = 0xFF808080;
    /** Of soil that takes the colour of its biome elsewhere. */
    private static final int GRASS = 0xFF6AAA40;
    /** The original's set of pictures for materials that have none. */
    private static final String PLAIN = "dull";
    private static final float RIM = 2 / 16F;

    /** A picture with its colour. */
    private record Look(TextureAtlasSprite sprite, int color) {}

    private SurfaceDrawing() {}

    /**
     * Draws a flat square.
     *
     * @param rim    distance to the sides of the block, from 0 to 1
     * @param height above the ground, from 0 to 1
     */
    static void drawTop(Surface surface, float rim, float height, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!surface.isThere()) return;
        if (surface.fluid().isEmpty()) {
            MetalSurface.draw(dustOf(surface.material()), colorOf(surface.material()), rim, height, pose, buffers, light);
            return;
        }
        IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(surface.fluid().getFluid());
        MetalSurface.draw(look.getStillTexture(surface.fluid()), look.getTintColor(surface.fluid()), rim, height, pose, buffers, light);
    }

    /** Draws a heap with sides, but nothing below it. */
    static void drawBox(Surface surface, float bottom, float top, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!surface.isThere()) return;
        VertexConsumer vertices = buffers.getBuffer(RenderType.cutout());
        for (Direction side : Direction.values()) if (side != Direction.DOWN) drawSide(side, lookOf(surface, side), bottom, top, pose.last(), vertices, light);
    }

    private static void drawSide(Direction side, Look look, float bottom, float top, PoseStack.Pose pose, VertexConsumer vertices, int light) {
        float end = 1 - RIM;
        // Counterclockwise, as seen from outside.
        float[][] corners = switch (side) {
            case UP -> new float[][] {{RIM, top, RIM}, {RIM, top, end}, {end, top, end}, {end, top, RIM}};
            case NORTH -> new float[][] {{end, top, RIM}, {end, bottom, RIM}, {RIM, bottom, RIM}, {RIM, top, RIM}};
            case SOUTH -> new float[][] {{RIM, top, end}, {RIM, bottom, end}, {end, bottom, end}, {end, top, end}};
            case WEST -> new float[][] {{RIM, top, RIM}, {RIM, bottom, RIM}, {RIM, bottom, end}, {RIM, top, end}};
            case EAST -> new float[][] {{end, top, end}, {end, bottom, end}, {end, bottom, RIM}, {end, top, RIM}};
            case DOWN -> throw new IllegalArgumentException("Nobody can see that side");
        };
        Vec3i normal = side.getNormal();
        for (float[] corner : corners) {
            float u = side.getAxis() == Direction.Axis.X ? corner[2] : corner[0];
            float v = side == Direction.UP ? corner[2] : 1 - corner[1];
            vertices.addVertex(pose, corner[0], corner[1], corner[2]).setColor(look.color()).setUv(look.sprite().getU(u), look.sprite().getV(v))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.getX(), normal.getY(), normal.getZ());
        }
    }

    private static Look lookOf(Surface surface, Direction side) {
        if (surface.ground() == null) {
            return new Look(Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(dustOf(surface.material())), colorOf(surface.material()));
        }
        BlockState state = surface.ground().defaultBlockState();
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        List<BakedQuad> quads = model.getQuads(state, side, RandomSource.create(0), ModelData.EMPTY, null);
        if (quads.isEmpty()) return new Look(model.getParticleIcon(ModelData.EMPTY), OPAQUE | 0xFFFFFF);
        return new Look(quads.getFirst().getSprite(), quads.getFirst().isTinted() ? GRASS : OPAQUE | 0xFFFFFF);
    }

    private static ResourceLocation dustOf(Material material) {
        String set = material == null ? PLAIN : ResourceNames.toSnakeCase(material.blockTextureSet());
        return GregTech.id("block/material/" + set + "/block_dust");
    }

    private static int colorOf(Material material) {
        return material == null ? GREY : material.colors().opaqueArgb(MatterState.SOLID);
    }
}
