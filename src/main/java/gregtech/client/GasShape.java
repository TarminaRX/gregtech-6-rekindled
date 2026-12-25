package gregtech.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Draws gas upside down, because it hangs from the ceiling. The game can only draw fluids that lie on the ground. */
final class GasShape {
    private static final float GAP = 0.001F;

    private GasShape() {}

    static void draw(FluidState gas, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, ResourceLocation texture) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
        boolean continuesBelow = isGas(gas, level, pos.below());
        float bottom = continuesBelow ? 0 : 1 - gas.getOwnHeight();
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            BlockState neighbour = level.getBlockState(beside);
            if (neighbour.getFluidState().getType().isSame(gas.getType())) continue;
            boolean isOpenBelow = side == Direction.DOWN && bottom > 0;
            if (!isOpenBelow && neighbour.isFaceSturdy(level, beside, side.getOpposite())) continue;
            face(buffer, pos, side, bottom, sprite, level.getShade(side, true), LevelRenderer.getLightColor(level, pos));
        }
    }

    private static boolean isGas(FluidState gas, BlockAndTintGetter level, BlockPos pos) {
        return level.getFluidState(pos).getType().isSame(gas.getType());
    }

    /** From both sides, as one can stand in it. */
    private static void face(VertexConsumer buffer, BlockPos pos, Direction side, float bottom, TextureAtlasSprite sprite, float shade, int light) {
        float x = pos.getX() & 15;
        float y = pos.getY() & 15;
        float z = pos.getZ() & 15;
        float low = bottom + GAP;
        float high = 1 - GAP;
        float[][] corners = switch (side) {
            case DOWN -> new float[][] {{0, low, 1}, {0, low, 0}, {1, low, 0}, {1, low, 1}};
            case UP -> new float[][] {{0, high, 0}, {0, high, 1}, {1, high, 1}, {1, high, 0}};
            case NORTH -> new float[][] {{1, high, GAP}, {1, low, GAP}, {0, low, GAP}, {0, high, GAP}};
            case SOUTH -> new float[][] {{0, high, high}, {0, low, high}, {1, low, high}, {1, high, high}};
            case WEST -> new float[][] {{GAP, high, 0}, {GAP, low, 0}, {GAP, low, 1}, {GAP, high, 1}};
            case EAST -> new float[][] {{high, high, 1}, {high, low, 1}, {high, low, 0}, {high, high, 0}};
        };
        boolean isVertical = side.getAxis().isVertical();
        for (int i = 0; i < 2 * corners.length; i++) {
            float[] corner = corners[i < corners.length ? i : 2 * corners.length - 1 - i];
            float u = side.getAxis() == Direction.Axis.X ? corner[2] : corner[0];
            float v = isVertical ? corner[2] : 1 - corner[1];
            buffer.addVertex(x + corner[0], y + corner[1], z + corner[2]).setColor(shade, shade, shade, 1).setUv(sprite.getU(u), sprite.getV(v))
                    .setLight(light).setNormal(side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }
}
