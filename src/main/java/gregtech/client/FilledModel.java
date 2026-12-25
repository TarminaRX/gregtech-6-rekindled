package gregtech.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

/** A block that shows what is in it, both in the world and in the inventory. */
final class FilledModel extends BakedModelWrapper<BakedModel> {
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;
    private static final int FULL_LIGHT = 15;
    private static final int KNOWN_ITEMS = 256;

    /** Turns contents into faces. */
    interface Filling {
        /** Something with an identity that says how a stack looks, or null if it is empty. */
        @Nullable Object of(ItemStack stack);

        List<BakedQuad> facesOfItem(Object look);

        List<BakedQuad> facesOfBlock(BlockState state, ModelData data);
    }

    private final Filling filling;
    private final Cache<Object, BakedModel> items = CacheBuilder.newBuilder().maximumSize(KNOWN_ITEMS).build();
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            Object look = filling.of(stack);
            if (look == null) return model;
            try {
                return items.get(look, () -> new Item(filling.facesOfItem(look)));
            } catch (ExecutionException e) {
                throw new IllegalStateException("Cannot show " + stack, e);
            }
        }
    };

    FilledModel(BakedModel empty, Filling filling) {
        super(empty);
        this.filling = Objects.requireNonNull(filling);
    }

    /**
     * One face of a box in sixteenths of a block. It shows the part of its texture that lies there.
     *
     * @param color   that the texture is multiplied with
     * @param uvs     another part of the texture, or null
     */
    static BakedQuad face(Vector3f from, Vector3f to, Direction side, TextureAtlasSprite sprite, int color, boolean glows,
                          float @Nullable [] uvs, BlockModelRotation rotation) {
        ExtraFaceData extra = new ExtraFaceData(OPAQUE | color, glows ? FULL_LIGHT : 0, glows ? FULL_LIGHT : 0, !glows);
        BlockElementFace face = new BlockElementFace(null, NO_TINT, "", new BlockFaceUV(uvs, 0));
        BlockElement element = new BlockElement(from, to, Map.of(side, face), null, true, extra);
        return UnbakedGeometryHelper.bakeElementFace(element, face, sprite, side, rotation);
    }

    /** How far a model that faces north has to turn. */
    static BlockModelRotation turnedTo(Direction facing) {
        return BlockModelRotation.by(0, ((int) facing.toYRot() + 180) % 360);
    }

    private static List<BakedQuad> join(List<BakedQuad> empty, List<BakedQuad> filling) {
        if (filling.isEmpty()) return empty;
        List<BakedQuad> all = new ArrayList<>(empty);
        all.addAll(filling);
        return all;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> empty = super.getQuads(state, side, random, data, renderType);
        return side != null || state == null ? empty : join(empty, filling.facesOfBlock(state, data));
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    /** In the inventory, where it does not change. */
    private final class Item extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> faces;

        Item(List<BakedQuad> faces) {
            super(FilledModel.this.originalModel);
            this.faces = List.copyOf(faces);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            List<BakedQuad> empty = super.getQuads(state, side, random);
            return side != null ? empty : join(empty, faces);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData data, @Nullable RenderType renderType) {
            List<BakedQuad> empty = super.getQuads(state, side, random, data, renderType);
            return side != null ? empty : join(empty, faces);
        }

        /** Otherwise the game would ask the empty model directly. */
        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
