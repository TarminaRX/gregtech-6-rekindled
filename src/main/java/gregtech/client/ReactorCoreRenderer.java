package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.GregTech;
import gregtech.machine.reactor.ReactorCoreBlockEntity;
import gregtech.machine.reactor.ReactorProcess;
import gregtech.machine.reactor.ReactorRodBlock;
import gregtech.machine.reactor.RodType.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Draws the coolant behind the windows of a reactor core, and its rods, which look out at the top. */
final class ReactorCoreRenderer implements BlockEntityRenderer<ReactorCoreBlockEntity> {
    private static final int BLOCK = 16;
    private static final int WALL = 2;
    /** Keeps the coolant from flickering on the inside of the walls. */
    private static final float GAP = 0.01F;
    private static final int ROD_WIDTH = 4;
    private static final int ROD_BOTTOM = 1;
    private static final int ROD_TOP = 17;
    private static final int CENTER = 6;
    private static final int NEAR = 2;
    private static final int FAR = 10;
    private static final int WHITE = 0xFFFFFFFF;
    /** The original gives the frame of a rod that is off the colour of lead. */
    private static final int FRAME_WHEN_OFF = 0xFF3C286E;

    /** A box in sixteenths of a block. */
    private record Box(float fromX, float fromY, float fromZ, float toX, float toY, float toZ) {}

    @Override
    public void render(ReactorCoreBlockEntity core, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        ReactorProcess process = core.process();
        for (int slot = 0; slot < process.slots(); slot++) {
            if (Block.byItem(core.rodIn(slot).getItem()) instanceof ReactorRodBlock rod) drawRod(rod, PaintRendering.colorOf(core.rodIn(slot), rod.color()), boxOf(slot, process.slots()), process.isActive(slot), pose, buffer, light);
        }
        FluidStack coolant = core.coolant();
        if (coolant.isEmpty()) return;
        IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(coolant.getFluid());
        Box inside = new Box(WALL + GAP, WALL, WALL + GAP, BLOCK - WALL - GAP, BLOCK - WALL, BLOCK - WALL - GAP);
        for (Direction side : Direction.values()) {
            if (side.getAxis().isHorizontal()) drawSide(inside, side, sprite(look.getStillTexture(coolant)), look.getTintColor(coolant), pose, buffer, light);
        }
    }

    private static Box boxOf(int slot, int slots) {
        int x = slots == 1 ? CENTER : slot < 2 ? NEAR : FAR;
        int z = slots == 1 ? CENTER : slot % 2 == 0 ? NEAR : FAR;
        return new Box(x, ROD_BOTTOM, z, x + ROD_WIDTH, ROD_TOP, z + ROD_WIDTH);
    }

    private static void drawRod(ReactorRodBlock rod, int color, Box box, boolean isActive, PoseStack pose, VertexConsumer buffer, int light) {
        int inside = FastColor.ARGB32.opaque(color);
        int glow = rod.type().kind() == Kind.FUEL ? LightTexture.FULL_BRIGHT : light;
        int frame = isActive ? WHITE : FRAME_WHEN_OFF;
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            String part = side == Direction.UP ? "top" : "sides";
            drawSide(box, side, rodSprite("colored", part), inside, pose, buffer, glow);
            drawSide(box, side, rodSprite("overlay", part), frame, pose, buffer, light);
        }
    }

    private static TextureAtlasSprite rodSprite(String layer, String part) {
        return sprite(GregTech.id("block/machine/reactor/rod/" + layer + "/" + part));
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    /** Shows the part of the texture that lies there, like the faces of a block. */
    private static void drawSide(Box box, Direction side, TextureAtlasSprite sprite, int color, PoseStack pose, VertexConsumer buffer, int light) {
        float shade = Minecraft.getInstance().level == null || light == LightTexture.FULL_BRIGHT ? 1 : Minecraft.getInstance().level.getShade(side, true);
        int shaded = FastColor.ARGB32.multiply(color, FastColor.ARGB32.colorFromFloat(1, shade, shade, shade));
        Corner corner = (x, y, z) -> {
            float u = side.getAxis() == Direction.Axis.X ? z : x;
            float v = side.getAxis() == Direction.Axis.Y ? z : Math.max(0, BLOCK - y);
            buffer.addVertex(pose.last(), x / BLOCK, y / BLOCK, z / BLOCK).setColor(shaded).setUv(sprite.getU(u / BLOCK), sprite.getV(v / BLOCK))
                    .setLight(light).setNormal(pose.last(), side.getStepX(), side.getStepY(), side.getStepZ());
        };
        // Anticlockwise, as seen from outside.
        switch (side) {
            case UP -> {
                corner.add(box.fromX, box.toY, box.fromZ);
                corner.add(box.fromX, box.toY, box.toZ);
                corner.add(box.toX, box.toY, box.toZ);
                corner.add(box.toX, box.toY, box.fromZ);
            }
            case DOWN -> {
                corner.add(box.fromX, box.fromY, box.toZ);
                corner.add(box.fromX, box.fromY, box.fromZ);
                corner.add(box.toX, box.fromY, box.fromZ);
                corner.add(box.toX, box.fromY, box.toZ);
            }
            case NORTH -> {
                corner.add(box.toX, box.toY, box.fromZ);
                corner.add(box.toX, box.fromY, box.fromZ);
                corner.add(box.fromX, box.fromY, box.fromZ);
                corner.add(box.fromX, box.toY, box.fromZ);
            }
            case SOUTH -> {
                corner.add(box.fromX, box.toY, box.toZ);
                corner.add(box.fromX, box.fromY, box.toZ);
                corner.add(box.toX, box.fromY, box.toZ);
                corner.add(box.toX, box.toY, box.toZ);
            }
            case WEST -> {
                corner.add(box.fromX, box.toY, box.fromZ);
                corner.add(box.fromX, box.fromY, box.fromZ);
                corner.add(box.fromX, box.fromY, box.toZ);
                corner.add(box.fromX, box.toY, box.toZ);
            }
            case EAST -> {
                corner.add(box.toX, box.toY, box.toZ);
                corner.add(box.toX, box.fromY, box.toZ);
                corner.add(box.toX, box.fromY, box.fromZ);
                corner.add(box.toX, box.toY, box.fromZ);
            }
        }
    }

    private interface Corner {
        void add(float x, float y, float z);
    }
}
