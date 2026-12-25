package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.GregTech;
import gregtech.machine.crucible.CrucibleInterior;
import gregtech.machine.multiblock.tank.LargeCrucibleBlock;
import gregtech.machine.multiblock.tank.LargeCrucibleBlockEntity;
import gregtech.registry.LargeTanks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws a complete large crucible: four walls half a block thick, a floor, and what is inside. The parts themselves are
 * invisible then. As in the original, each picture covers the whole side of a wall.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class LargeCrucibleRenderer implements BlockEntityRenderer<LargeCrucibleBlockEntity> {
    private static final ResourceLocation SIDE = GregTech.id("block/machine/multiblock/crucible/colored/side");
    private static final ResourceLocation TOP = GregTech.id("block/machine/multiblock/crucible/colored/top");
    private static final int VIEW_DISTANCE = 256;
    private static final float START = -0.999F;
    private static final float END = 1.999F;
    private static final float INNER_START = -0.5F;
    private static final float INNER_END = 1.5F;
    private static final float HEIGHT = 3;
    private static final float FLOOR = 1.125F;
    private static final float LEVELS_PER_BLOCK = 150;

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LargeTanks.CRUCIBLE_ENTITY.get(), context -> new LargeCrucibleRenderer());
    }

    /** Nothing else shows the walls, so they must not disappear before the blocks around them do. */
    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(LargeCrucibleBlockEntity crucible) {
        BlockPos pos = crucible.getBlockPos();
        return new AABB(pos.getX() - 1, pos.getY(), pos.getZ() - 1, pos.getX() + 2, pos.getY() + 3, pos.getZ() + 2);
    }

    @Override
    public void render(LargeCrucibleBlockEntity crucible, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!crucible.isDisplayedComplete() || crucible.getLevel() == null) return;
        int normal = PaintRendering.colorOf(crucible, ((LargeCrucibleBlock) crucible.getBlockState().getBlock()).color());
        int color = 0xFF000000 | (crucible.isDisplayedOverheating() ? CrucibleRendering.glowing(normal) : normal);
        Painter painter = new Painter(pose.last(), buffers.getBuffer(RenderType.cutout()), color);
        int inside = LevelRenderer.getLightColor(crucible.getLevel(), crucible.getBlockPos().above());
        int above = LevelRenderer.getLightColor(crucible.getLevel(), crucible.getBlockPos().above(3));

        for (Direction side : Direction.Plane.HORIZONTAL) {
            int outside = LevelRenderer.getLightColor(crucible.getLevel(), crucible.getBlockPos().above().relative(side, 2));
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            painter.wall(side, positive ? END : START, outside);
            painter.wall(side.getOpposite(), positive ? INNER_END : INNER_START, inside);
        }
        painter.flat(TOP, START, START, INNER_START, END, HEIGHT, above);
        painter.flat(TOP, INNER_END, START, END, END, HEIGHT, above);
        painter.flat(TOP, INNER_START, START, INNER_END, INNER_START, HEIGHT, above);
        painter.flat(TOP, INNER_START, INNER_END, INNER_END, END, HEIGHT, above);
        painter.flat(TOP, START, START, END, END, FLOOR, inside);
        drawContents(crucible.interior(), pose, buffers, inside);
    }

    /** The surface is the same as in a small crucible, three times as wide. */
    private static void drawContents(CrucibleInterior interior, PoseStack pose, MultiBufferSource buffers, int light) {
        if (interior.displayedLevel() == 0) return;
        float height = FLOOR + interior.displayedLevel() / LEVELS_PER_BLOCK;
        pose.pushPose();
        pose.translate(START, 0, START);
        pose.scale(END - START, 1, END - START);
        if (interior.displayedMaterial() != null) MetalSurface.drawMolten(interior.displayedMaterial(), 0, height, pose, buffers);
        else MetalSurface.draw(CrucibleRenderer.SOLID, CrucibleRenderer.DARK_GRAY, 0, height, pose, buffers, light);
        pose.popPose();
    }

    private record Painter(PoseStack.Pose pose, VertexConsumer vertices, int color) {
        /** @param at where on the axis of the direction that it looks to */
        void wall(Direction facing, float at, int light) {
            TextureAtlasSprite sprite = sprite(SIDE);
            // Seen from the front, from the upper left corner and counterclockwise.
            Direction right = facing.getCounterClockWise();
            boolean leftIsStart = right.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            float left = leftIsStart ? START : END;
            float rightEnd = leftIsStart ? END : START;
            float[][] corners = {{left, HEIGHT, 0, 0}, {left, 0, 0, 1}, {rightEnd, 0, 1, 1}, {rightEnd, HEIGHT, 1, 0}};
            for (float[] corner : corners) {
                boolean alongX = right.getAxis() == Direction.Axis.X;
                add(sprite, alongX ? corner[0] : at, corner[1], alongX ? at : corner[0], corner[2], corner[3], facing, light);
            }
        }

        void flat(ResourceLocation texture, float startX, float startZ, float endX, float endZ, float height, int light) {
            TextureAtlasSprite sprite = sprite(texture);
            add(sprite, startX, height, startZ, 0, 0, Direction.UP, light);
            add(sprite, startX, height, endZ, 0, 1, Direction.UP, light);
            add(sprite, endX, height, endZ, 1, 1, Direction.UP, light);
            add(sprite, endX, height, startZ, 1, 0, Direction.UP, light);
        }

        private void add(TextureAtlasSprite sprite, float x, float y, float z, float u, float v, Direction normal, int light) {
            float shade = Minecraft.getInstance().level.getShade(normal, true);
            vertices.addVertex(pose, x, y, z).setColor(shaded(16, shade), shaded(8, shade), shaded(0, shade), 255)
                    .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }

        private int shaded(int shift, float shade) {
            return (int) ((color >> shift & 255) * shade);
        }

        private static TextureAtlasSprite sprite(ResourceLocation texture) {
            return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        }
    }
}
