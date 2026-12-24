package gregtech.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** A block model that puts itself together out of boxes, for blocks with too many shapes to have a file for each. */
abstract class BoxModel implements IDynamicBakedModel {
    private static final int FULL_LIGHT = 15;

    /** The visible faces for one shape, by the side of the block that can hide them. */
    protected static final class Shape {
        private final Map<Direction, List<BakedQuad>> onSides = new EnumMap<>(Direction.class);
        private final List<BakedQuad> inside = new ArrayList<>();

        /** @param blockSide the side of the block that a face lies on, or null if it is further in */
        void add(@Nullable Direction blockSide, BakedQuad face) {
            (blockSide == null ? inside : onSides.computeIfAbsent(blockSide, side -> new ArrayList<>())).add(face);
        }

        List<BakedQuad> on(@Nullable Direction side) {
            return side == null ? inside : onSides.getOrDefault(side, List.of());
        }
    }

    private final TextureAtlasSprite particle;
    private final ItemTransforms transforms;
    private final ChunkRenderTypeSet blockRenderTypes;
    private final List<RenderType> itemRenderTypes;

    protected BoxModel(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
        particle = sprites.apply(context.getMaterial("particle"));
        transforms = context.getTransforms();
        RenderTypeGroup renderTypes = context.getRenderType(context.getRenderTypeHint());
        blockRenderTypes = ChunkRenderTypeSet.of(renderTypes.block());
        itemRenderTypes = List.of(renderTypes.entity());
    }

    /** One face of a box in sixteenths of a block. It shows the part of its texture that lies there. */
    protected static BakedQuad face(Vector3f from, Vector3f to, Direction side, TextureAtlasSprite sprite, int tint, boolean glowing) {
        BlockElementFace face = new BlockElementFace(null, tint, "", new BlockFaceUV(null, 0));
        BlockElement element = new BlockElement(from, to, Map.of(side, face), null, true,
                glowing ? new ExtraFaceData(0xFFFFFFFF, FULL_LIGHT, FULL_LIGHT, false) : ExtraFaceData.DEFAULT);
        return UnbakedGeometryHelper.bakeElementFace(element, face, sprite, side, BlockModelRotation.X0_Y0);
    }

    @Override
    public final ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return blockRenderTypes;
    }

    @Override
    public final List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
        return itemRenderTypes;
    }

    @Override
    @SuppressWarnings("deprecation")
    public final TextureAtlasSprite getParticleIcon() {
        return particle;
    }

    @Override
    @SuppressWarnings("deprecation")
    public final ItemTransforms getTransforms() {
        return transforms;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public final boolean isGui3d() {
        return true;
    }

    @Override
    public final boolean usesBlockLight() {
        return true;
    }

    @Override
    public final boolean isCustomRenderer() {
        return false;
    }
}
