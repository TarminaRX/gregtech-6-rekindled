package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.GregTech;
import gregtech.material.MatterState;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Draws the flat surface of the metal in a crucible or mold, or of any other fluid. */
final class MetalSurface {
    private MetalSurface() {}

    /** Molten metal shines in its own light. */
    static void drawMolten(Material material, float rim, float height, PoseStack pose, MultiBufferSource buffers) {
        draw(textureOf(material, "molten"), material.colors().opaqueArgb(MatterState.LIQUID), rim, height, pose, buffers, LightTexture.FULL_BRIGHT);
    }

    static void drawSolid(Material material, float rim, float height, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(textureOf(material, "block_solid"), material.colors().opaqueArgb(MatterState.SOLID), rim, height, pose, buffers, light);
    }

    /**
     * Draws a square that faces upwards.
     *
     * @param rim    distance to the sides of the block, from 0 to 1
     * @param height above the ground, from 0 to 1
     */
    static void draw(ResourceLocation texture, int color, float rim, float height, PoseStack pose, MultiBufferSource buffers, int light) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        VertexConsumer vertices = buffers.getBuffer(RenderType.cutout());
        float end = 1 - rim;
        addCorner(vertices, pose.last(), sprite, color, rim, height, rim, light);
        addCorner(vertices, pose.last(), sprite, color, rim, height, end, light);
        addCorner(vertices, pose.last(), sprite, color, end, height, end, light);
        addCorner(vertices, pose.last(), sprite, color, end, height, rim, light);
    }

    private static void addCorner(VertexConsumer vertices, PoseStack.Pose pose, TextureAtlasSprite sprite, int color,
                                  float x, float y, float z, int light) {
        vertices.addVertex(pose, x, y, z).setColor(color).setUv(sprite.getU(x), sprite.getV(z))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    private static ResourceLocation textureOf(Material material, String name) {
        return GregTech.id("block/material/" + ResourceNames.toSnakeCase(material.blockTextureSet()) + "/" + name);
    }
}
