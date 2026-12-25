package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.GregTech;
import gregtech.pipe.ConnectorBlock;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import gregtech.tool.Turnable;
import gregtech.tool.WrenchItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;

import java.util.Set;

/**
 * The grid on the side of a block that shows where to click with a wrench, as the original draws it. The middle of a side
 * means that side, the edges the sides next to them, and the corners the opposite side. Where a pipe or wire is
 * connected, its area is crossed out.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
public final class ToolGridRendering {
    /** Those that the original names; newer ones with a front behave alike but get no grid, as there. */
    private static final Set<Block> TURNED_BY_WRENCH = Set.of(Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.FURNACE, Blocks.DROPPER,
            Blocks.DISPENSER, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.HOPPER, Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN);
    private static final double LIFT = 0.0025;
    private static final double BORDER = 0.25;
    private static final int PULSE_TICKS = 21;

    private ToolGridRendering() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHighlight(RenderHighlightEvent.Block event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || !(player.getMainHandItem().getItem() instanceof MaterialToolItem tool)) return;
        BlockHitResult target = event.getTarget();
        BlockPos pos = target.getBlockPos();
        BlockState state = minecraft.level.getBlockState(pos);
        if (!showsGrid(tool.usedAs(), state)) return;
        draw(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()), event.getCamera().getPosition(),
                pos, target.getDirection(), state, minecraft.level.getGameTime());
    }

    static boolean showsGrid(ToolProperties tool, BlockState state) {
        if (state.getBlock() instanceof ConnectorBlock connector) return tool == connector.connectingToolKind();
        if (tool != ToolTypes.WRENCH) return false;
        return state.getBlock() instanceof Turnable || TURNED_BY_WRENCH.contains(state.getBlock());
    }

    private static void draw(PoseStack poses, VertexConsumer lines, Vec3 camera, BlockPos pos, Direction face, BlockState state, long time) {
        float shade = (float) (time % (2 * PULSE_TICKS) < PULSE_TICKS ? 0.25 + (time % PULSE_TICKS) / 40.0 : 0.75 - (time % PULSE_TICKS) / 40.0);
        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        Matrix4f pose = poses.last().pose();
        Face plane = new Face(face);
        for (double at : new double[] {BORDER, 1 - BORDER}) {
            plane.line(lines, pose, poses, at, 0, at, 1, shade);
            plane.line(lines, pose, poses, 0, at, 1, at, shade);
        }
        if (state.getBlock() instanceof ConnectorBlock) {
            double[] starts = {0, BORDER, 1 - BORDER};
            double[] ends = {BORDER, 1 - BORDER, 1};
            for (int across = 0; across < 3; across++) {
                for (int along = 0; along < 3; along++) {
                    Direction side = WrenchItem.targetSide(face, plane.point((starts[across] + ends[across]) / 2, (starts[along] + ends[along]) / 2, 0));
                    if (!ConnectorBlock.isConnected(state, side)) continue;
                    plane.line(lines, pose, poses, starts[across], starts[along], ends[across], ends[along], shade);
                    plane.line(lines, pose, poses, starts[across], ends[along], ends[across], starts[along], shade);
                }
            }
        }
        poses.popPose();
    }

    /** A side of the block, with the two axes along it in the order of {@link WrenchItem#targetSide}. */
    private record Face(Direction face) {
        private Axis across() {
            return face.getAxis() == Axis.X ? Axis.Z : Axis.X;
        }

        private Axis along() {
            return face.getAxis() == Axis.Y ? Axis.Z : Axis.Y;
        }

        /** A point on the side, slightly in front of it so that it can be seen. */
        Vec3 point(double across, double along, double lift) {
            double out = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + lift : -lift;
            double x = face.getAxis() == Axis.X ? out : across() == Axis.X ? across : along;
            double y = face.getAxis() == Axis.Y ? out : along() == Axis.Y ? along : across;
            double z = face.getAxis() == Axis.Z ? out : across() == Axis.Z ? across : along;
            return new Vec3(x, y, z);
        }

        void line(VertexConsumer lines, Matrix4f pose, PoseStack poses, double fromAcross, double fromAlong, double toAcross, double toAlong, float shade) {
            Vec3 from = point(fromAcross, fromAlong, LIFT);
            Vec3 to = point(toAcross, toAlong, LIFT);
            Vec3 normal = to.subtract(from).normalize();
            lines.addVertex(pose, (float) from.x, (float) from.y, (float) from.z).setColor(shade, shade, shade, 0.5F)
                    .setNormal(poses.last(), (float) normal.x, (float) normal.y, (float) normal.z);
            lines.addVertex(pose, (float) to.x, (float) to.y, (float) to.z).setColor(shade, shade, shade, 0.5F)
                    .setNormal(poses.last(), (float) normal.x, (float) normal.y, (float) normal.z);
        }
    }
}
