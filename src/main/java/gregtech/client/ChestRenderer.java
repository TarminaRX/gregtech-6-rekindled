package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import gregtech.GregTech;
import gregtech.machine.storage.ChestBlock;
import gregtech.machine.storage.ChestBlockEntity;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draws a chest and its lid: first in the colour of its material, and then what is not coloured above it. */
final class ChestRenderer implements BlockEntityRenderer<ChestBlockEntity> {
    static final ModelLayerLocation SHAPE = new ModelLayerLocation(GregTech.id("chest"), "main");

    private static final int OPAQUE = 0xFF000000;
    private static final int WHITE = -1;
    private static final int TEXTURE_SIZE = 64;

    /** Both layers of each kind of chest. They are all on one sheet, so that many chests are drawn at once. */
    private static final Map<ChestBlock.Look, List<Material>> TEXTURES = new EnumMap<>(ChestBlock.Look.class);

    static {
        Arrays.stream(ChestBlock.Look.values()).forEach(look -> TEXTURES.put(look, List.of(texture(look, "colored"), texture(look, "plain"))));
    }

    private final ModelPart lid;
    private final ModelPart knob;
    private final ModelPart bottom;

    ChestRenderer(BlockEntityRendererProvider.Context context) {
        this(context.getModelSet());
    }

    ChestRenderer(EntityModelSet models) {
        ModelPart shape = models.bakeLayer(SHAPE);
        lid = shape.getChild("lid");
        knob = shape.getChild("knob");
        bottom = shape.getChild("bottom");
    }

    private static Material texture(ChestBlock.Look look, String layer) {
        return new Material(Sheets.CHEST_SHEET, GregTech.id("entity/chest/" + look.texture() + "_" + layer));
    }

    /** The numbers are the original's, and so is the direction of its axes: down is up. */
    static LayerDefinition createShape() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 0).addBox(0, -5, -14, 14, 5, 14), PartPose.offset(1, 7, 15));
        mesh.getRoot().addOrReplaceChild("knob", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -2, -15, 2, 4, 1), PartPose.offset(8, 7, 15));
        mesh.getRoot().addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(0, 19).addBox(0, 0, 0, 14, 10, 14), PartPose.offset(1, 6, 1));
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    @Override
    public void render(ChestBlockEntity chest, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ChestBlock block = (ChestBlock) chest.getBlockState().getBlock();
        draw(block, PaintRendering.colorOf(chest, block.color()), chest.getBlockState().getValue(ChestBlock.FACING), chest.getOpenNess(partialTick), pose, buffers, light, overlay);
    }

    /**
     * @param material the colour below what is not coloured
     * @param openness from 0 to 1
     */
    void draw(ChestBlock block, int material, Direction facing, float openness, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float closed = 1 - openness;
        lid.xRot = -(1 - closed * closed * closed) * (float) Math.PI / 2;
        knob.xRot = lid.xRot;
        pose.pushPose();
        pose.translate(0, 1, 1);
        pose.scale(1, -1, -1);
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(facing.toYRot()));
        pose.translate(-0.5F, -0.5F, -0.5F);
        List<Material> layers = TEXTURES.get(block.look());
        for (int layer = 0; layer < layers.size(); layer++) {
            var buffer = layers.get(layer).buffer(buffers, RenderType::entityCutout);
            int color = layer == 0 ? OPAQUE | material : WHITE;
            lid.render(pose, buffer, light, overlay, color);
            knob.render(pose, buffer, light, overlay, color);
            bottom.render(pose, buffer, light, overlay, color);
        }
        pose.popPose();
    }
}
