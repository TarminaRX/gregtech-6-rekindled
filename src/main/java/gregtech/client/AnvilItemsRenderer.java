package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.anvil.AnvilBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the items lying flat on the two halves of an anvil. The original builds little ingots and gems instead. */
final class AnvilItemsRenderer implements BlockEntityRenderer<AnvilBlockEntity> {
    private static final float SURFACE = 12.5F / 16;
    private static final float FIRST_HALF = 0.28F;
    private static final float SECOND_HALF = 0.72F;
    private static final float SCALE = 0.4F;

    private final ItemRenderer itemRenderer;

    AnvilItemsRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(AnvilBlockEntity anvil, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        renderItem(anvil, 0, FIRST_HALF, pose, buffers, light, overlay);
        renderItem(anvil, 1, SECOND_HALF, pose, buffers, light, overlay);
    }

    private void renderItem(AnvilBlockEntity anvil, int slot, float position, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay) {
        ItemStack stack = anvil.item(slot);
        if (stack.isEmpty()) return;
        boolean longInX = AnvilBlock.isLongInX(anvil.getBlockState());
        pose.pushPose();
        pose.translate(longInX ? position : 0.5F, SURFACE, longInX ? 0.5F : position);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(SCALE, SCALE, SCALE);
        itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, anvil.getLevel(), 0);
        pose.popPose();
    }
}
