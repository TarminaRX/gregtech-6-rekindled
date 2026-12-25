package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import gregtech.cover.Covers;
import gregtech.cover.CoverSide;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix3f;

/** Draws the stored item on the front of a mass storage, as flat as in the inventory, and how many there are. */
final class MassStorageRenderer implements BlockEntityRenderer<MassStorageBlockEntity> {
    private static final float ITEM_SIZE = 0.5F;
    private static final float ITEM_CENTER = 0.375F;
    private static final float FLAT = 0.001F;
    private static final float ITEM_GAP = 0.002F;
    private static final float PIXEL = 1 / 16F;
    /** A picture has every digit twice in each direction. */
    private static final float PART_OF_TEXTURE = 0.5F;

    private final ItemRenderer items;

    MassStorageRenderer(ItemRenderer items) {
        this.items = items;
    }

    @Override
    public void render(MassStorageBlockEntity storage, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (storage.storedKind().isEmpty()) return;
        Direction facing = storage.getBlockState().getValue(MassStorageBlock.FACING);
        CoverSide cover = Covers.at(storage, facing);
        if (cover != null) return;
        pose.pushPose();
        // From here on, the front is in the south.
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, -0.5, 0.5);
        if (!storage.getBlockState().getValue(MassStorageBlock.TAPED)) drawItem(storage, pose, buffers);
        drawDigits(storage, pose, buffers);
        pose.popPose();
    }

    private void drawItem(MassStorageBlockEntity storage, PoseStack pose, MultiBufferSource buffers) {
        BakedModel model = items.getModel(storage.storedKind(), storage.getLevel(), null, 0);
        pose.pushPose();
        pose.translate(0.5, ITEM_CENTER, ITEM_GAP);
        // The light falls on it as if it was not flat.
        Matrix3f normal = new Matrix3f(pose.last().normal());
        pose.scale(ITEM_SIZE, ITEM_SIZE, FLAT);
        pose.last().normal().set(normal);
        items.render(storage.storedKind(), ItemDisplayContext.GUI, false, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    private static void drawDigits(MassStorageBlockEntity storage, PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        for (StorageDigits.Digit digit : StorageDigits.of(storage.block(), storage.amount())) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(digit.texture());
            float left = digit.x() * PIXEL;
            float right = left + StorageDigits.SIZE * PIXEL;
            float bottom = StorageDigits.BOTTOM * PIXEL;
            float top = bottom + StorageDigits.SIZE * PIXEL;
            float u0 = sprite.getU(0);
            float u1 = sprite.getU(PART_OF_TEXTURE);
            float v0 = sprite.getV(0);
            float v1 = sprite.getV(PART_OF_TEXTURE);
            add(buffer, pose, left, bottom, u0, v1, digit.color());
            add(buffer, pose, right, bottom, u1, v1, digit.color());
            add(buffer, pose, right, top, u1, v0, digit.color());
            add(buffer, pose, left, top, u0, v0, digit.color());
        }
    }

    private static void add(VertexConsumer buffer, PoseStack pose, float x, float y, float u, float v, int color) {
        buffer.addVertex(pose.last(), x, y, StorageDigits.GAP).setColor(0xFF000000 | color).setUv(u, v)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, 1);
    }
}
