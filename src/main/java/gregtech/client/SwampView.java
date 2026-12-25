package gregtech.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import gregtech.fluid.world.WaterlikeBlock;
import gregtech.fluid.world.WorldFluidKind;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import org.joml.Matrix4f;

/** How dirty water looks: green, and from the inside as well. */
final class SwampView {
    private static final ResourceLocation UNDERWATER = ResourceLocation.withDefaultNamespace("textures/misc/underwater.png");
    private static final float OPACITY = 0.75F;

    private SwampView() {}

    /** It is lighter where it meets cleaner water. */
    static boolean touchesOtherWater(BlockAndTintGetter level, BlockPos pos) {
        if (isSwamp(level.getBlockState(pos.above()))) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState state = level.getBlockState(pos.relative(side));
            if (WaterlikeBlock.isAnyWater(state) && !isSwamp(state)) return true;
        }
        return false;
    }

    private static boolean isSwamp(BlockState state) {
        return state.is(WorldFluidKind.SWAMP.block());
    }

    static void tint(RenderBlockScreenEffectEvent event) {
        if (event.getOverlayType() != RenderBlockScreenEffectEvent.OverlayType.WATER) return;
        Player player = event.getPlayer();
        BlockPos eyes = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        if (!isSwamp(player.level().getBlockState(eyes))) return;
        event.setCanceled(true);

        float brightness = LightTexture.getBrightness(player.level().dimensionType(), player.level().getMaxLocalRawBrightness(eyes));
        float u = -player.getYRot() / 64;
        float v = player.getXRot() / 64;
        Matrix4f pose = event.getPoseStack().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, UNDERWATER);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(0, brightness / 2, 0, OPACITY);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(pose, -1, -1, -0.5F).setUv(4 + u, 4 + v);
        buffer.addVertex(pose, 1, -1, -0.5F).setUv(u, 4 + v);
        buffer.addVertex(pose, 1, 1, -0.5F).setUv(u, v);
        buffer.addVertex(pose, -1, 1, -0.5F).setUv(4 + u, v);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}
