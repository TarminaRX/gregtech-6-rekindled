package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import gregtech.GregTech;
import gregtech.machine.sensor.SensorBlock;
import gregtech.machine.sensor.SensorBlockEntity;
import gregtech.machine.sensor.SensorProcess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.List;

/** Draws the six glowing characters on the display of a sensor. */
final class SensorRenderer implements BlockEntityRenderer<SensorBlockEntity> {
    private static final float PIXEL = 1 / 16F;
    private static final int SIZE = 2;
    private static final int LEFT = 2;
    private static final int BOTTOM = 12;
    /** How far the front of the panel is from the side it hangs on, and the text in front of that. */
    private static final float FRONT = 2 * PIXEL + 0.005F;
    /** A picture has every character twice in each direction. */
    private static final float PART_OF_TEXTURE = 0.5F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFC00000;
    private static final int OPAQUE = 0xFF000000;

    @Override
    public void render(SensorBlockEntity sensor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        SensorProcess process = sensor.process();
        List<String> characters = process.characters(sensor.type().symbol());
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        pose.pushPose();
        // From here on, the display looks to the south.
        pose.translate(0.5, 0.5, 0.5);
        Direction front = sensor.getBlockState().getValue(SensorBlock.FACING);
        pose.mulPose(switch (front) {
            case UP -> Axis.XP.rotationDegrees(-90);
            case DOWN -> Axis.XP.rotationDegrees(90);
            default -> Axis.YP.rotationDegrees(-front.toYRot());
        });
        pose.translate(-0.5, -0.5, FRONT - 0.5);
        for (int i = 0; i < characters.size(); i++) {
            if (characters.get(i).isEmpty()) continue;
            boolean isSymbol = i == characters.size() - 1 && process.showsSymbol();
            draw(characters.get(i), LEFT + i * SIZE, isSymbol ? OPAQUE | sensor.type().symbolColor() : process.isComparedWithMaximum() ? RED : WHITE, pose, buffer);
        }
        pose.popPose();
    }

    private static void draw(String character, int x, int color, PoseStack pose, VertexConsumer buffer) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(GregTech.id("block/machine/sensor/character/" + character));
        float left = x * PIXEL;
        float right = left + SIZE * PIXEL;
        float bottom = BOTTOM * PIXEL;
        float top = bottom + SIZE * PIXEL;
        float u0 = sprite.getU(0);
        float u1 = sprite.getU(PART_OF_TEXTURE);
        float v0 = sprite.getV(0);
        float v1 = sprite.getV(PART_OF_TEXTURE);
        add(buffer, pose, left, bottom, u0, v1, color);
        add(buffer, pose, right, bottom, u1, v1, color);
        add(buffer, pose, right, top, u1, v0, color);
        add(buffer, pose, left, top, u0, v0, color);
    }

    private static void add(VertexConsumer buffer, PoseStack pose, float x, float y, float u, float v, int color) {
        buffer.addVertex(pose.last(), x, y, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, 1);
    }
}
