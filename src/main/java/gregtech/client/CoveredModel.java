package gregtech.client;

import gregtech.cover.Cover;
import gregtech.cover.Cover.Face;
import gregtech.cover.CoverPicture;
import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Any block with its covers. On a full side a cover is painted on, and elsewhere it is a thin box on a rod, as on pipes.
 *
 * <p>This only happens when the game builds the picture of a chunk, so covers cost nothing afterwards.
 */
final class CoveredModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Shown> SHOWN = new ModelProperty<>();
    private static final RenderType LAYER = RenderType.cutout();
    private static final int NOT_TINTED = -1;

    private static final float BLOCK = 16;
    private static final float THICKNESS = 2;
    /** Keeps pictures that lie on each other from flickering. */
    private static final float LAYER_DISTANCE = 0.01F;

    /** @param isFull for each side, whether the block fills it */
    private record Shown(Covers covers, boolean[] isFull) {}

    private final Function<Material, TextureAtlasSprite> sprites;

    CoveredModel(BakedModel original, Function<Material, TextureAtlasSprite> sprites) {
        super(original);
        this.sprites = sprites;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData original = super.getModelData(level, pos, state, data);
        Covers covers = Covers.of(level.getBlockEntity(pos));
        if (covers == null) return original;
        boolean[] isFull = new boolean[Direction.values().length];
        for (Direction side : Direction.values()) isFull[side.ordinal()] = Block.isFaceFull(state.getShape(level, pos), side);
        return original.derive().with(SHOWN, new Shown(covers, isFull)).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        ChunkRenderTypeSet original = super.getRenderTypes(state, random, data);
        return data.has(SHOWN) ? ChunkRenderTypeSet.union(original, ChunkRenderTypeSet.of(LAYER)) : original;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        Shown shown = data.get(SHOWN);
        if (shown == null || state == null || layer == null) return super.getQuads(state, side, random, data, layer);
        List<BakedQuad> quads = new ArrayList<>();
        if (super.getRenderTypes(state, random, data).contains(layer)) quads.addAll(super.getQuads(state, side, random, data, layer));
        if (layer != LAYER) return quads;
        for (Direction covered : Direction.values()) {
            CoverSide cover = shown.covers.at(covered);
            if (cover == null) continue;
            if (shown.isFull[covered.ordinal()] && !cover.cover().isRod()) {
                if (side == covered) paint(quads, cover);
            } else if (side == null) {
                addBox(quads, cover, state);
            }
        }
        return quads;
    }

    private void paint(List<BakedQuad> quads, CoverSide cover) {
        addFace(quads, new Vector3f(0), new Vector3f(BLOCK), cover.side(), cover.cover().surface(cover), LAYER_DISTANCE);
    }

    private void addBox(List<BakedQuad> quads, CoverSide side, BlockState state) {
        Cover cover = side.cover();
        float margin = (BLOCK - cover.rodWidth()) / 2;
        for (Direction face : Direction.values()) {
            if (face.getAxis() == side.side().getAxis()) continue;
            addFace(quads, start(side.side(), margin, BLOCK / 2), end(side.side(), margin, BLOCK / 2), face, cover.holder(side.design()), 0);
        }
        if (cover.isRod()) {
            addFace(quads, start(side.side(), margin, THICKNESS), end(side.side(), margin, THICKNESS), side.side(), cover.plate(side, Face.FRONT), LAYER_DISTANCE);
            return;
        }
        // The end of a pipe lies in the same place, and one of the two has to be on top.
        boolean isBehindPipe = cover.showsConnection() && state.getBlock() instanceof ConnectorBlock && ConnectorBlock.isConnected(state, side.side());
        for (Direction face : Direction.values()) {
            Face look = face == side.side() ? Face.FRONT : face == side.side().getOpposite() ? Face.BACK : Face.EDGE;
            float distance = look == Face.FRONT && isBehindPipe ? -4 * LAYER_DISTANCE : LAYER_DISTANCE;
            addFace(quads, start(side.side(), 0, THICKNESS), end(side.side(), 0, THICKNESS), face, cover.plate(side, look), distance);
        }
    }

    /** The lower corner of a box that reaches from a side into the block. */
    private static Vector3f start(Direction side, float margin, float depth) {
        return new Vector3f(margin).setComponent(side.getAxis().ordinal(), side.getAxisDirection() == AxisDirection.POSITIVE ? BLOCK - depth : 0);
    }

    private static Vector3f end(Direction side, float margin, float depth) {
        return new Vector3f(BLOCK - margin).setComponent(side.getAxis().ordinal(), side.getAxisDirection() == AxisDirection.POSITIVE ? BLOCK : depth);
    }

    private void addFace(List<BakedQuad> quads, Vector3f from, Vector3f to, Direction side, List<CoverPicture> pictures, float distance) {
        for (int i = 0; i < pictures.size(); i++) {
            CoverPicture picture = pictures.get(i);
            Vector3f shift = side.step().mul(distance + i * LAYER_DISTANCE);
            TextureAtlasSprite sprite = picture.copied() == null ? sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, picture.texture())) : sideOf(picture.copied());
            BakedQuad quad = BoxModel.face(new Vector3f(from).add(shift), new Vector3f(to).add(shift), side, sprite, NOT_TINTED, picture.glowing());
            quads.add(picture.color() == -1 ? quad : colored(quad, picture.color()));
        }
    }

    /** What a block looks like from the side, or if that is not a full square, what its splinters look like. */
    @SuppressWarnings("deprecation")
    private static TextureAtlasSprite sideOf(BlockState block) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(block);
        List<BakedQuad> faces = model.getQuads(block, Direction.NORTH, RandomSource.create(0));
        return faces.isEmpty() ? model.getParticleIcon() : faces.getFirst().getSprite();
    }

    private static BakedQuad colored(BakedQuad quad, int argb) {
        int[] vertices = quad.getVertices().clone();
        int abgr = argb & 0xFF00FF00 | argb << 16 & 0xFF0000 | argb >> 16 & 0xFF;
        int size = vertices.length / 4;
        for (int vertex = 0; vertex < 4; vertex++) vertices[vertex * size + 3] = abgr;
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }
}
