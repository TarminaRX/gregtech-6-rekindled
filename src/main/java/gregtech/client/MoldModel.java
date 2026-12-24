package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.machine.crucible.MoldBlockEntity;
import gregtech.machine.crucible.MoldItem;
import gregtech.machine.melting.MoldShapes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The empty tray of a mold, filled with a little block for every square that is not carved out. */
final class MoldModel extends BakedModelWrapper<BakedModel> {
    private static final int TINTED = 0;
    /** In sixteenths of a block. */
    private static final float RIM = 2;
    private static final float SQUARE = 12F / MoldShapes.SQUARES_PER_SIDE;
    private static final float HEIGHT = 3;
    private static final float TEXTURE_SIZE = 16;

    private final Map<Integer, List<BakedQuad>> quadsByShape = new ConcurrentHashMap<>();
    private final Map<Integer, BakedModel> itemsByShape = new ConcurrentHashMap<>();
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            return itemsByShape.computeIfAbsent(MoldItem.shapeOf(stack), Item::new);
        }
    };

    MoldModel(BakedModel tray) {
        super(tray);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        Integer shape = data.get(MoldBlockEntity.SHAPE);
        return withSquares(super.getQuads(state, side, random, data, renderType), side, shape == null ? MoldShapes.UNCARVED : shape);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    private List<BakedQuad> withSquares(List<BakedQuad> tray, @Nullable Direction side, int shape) {
        if (side != null) return tray;
        List<BakedQuad> all = new ArrayList<>(tray);
        all.addAll(quadsByShape.computeIfAbsent(shape, this::bakeSquares));
        return all;
    }

    private List<BakedQuad> bakeSquares(int shape) {
        List<BlockElement> squares = new ArrayList<>();
        for (int x = 0; x < MoldShapes.SQUARES_PER_SIDE; x++) {
            for (int z = 0; z < MoldShapes.SQUARES_PER_SIDE; z++) {
                if (!MoldShapes.isCarved(shape, x, z)) squares.add(square(shape, x, z));
            }
        }
        return UnbakedGeometryHelper.bakeElements(squares, material -> getParticleIcon(ModelData.EMPTY), BlockModelRotation.X0_Y0);
    }

    private static BlockElement square(int shape, int x, int z) {
        float fromX = RIM + x * SQUARE;
        float fromZ = RIM + z * SQUARE;
        Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
        faces.put(Direction.UP, face(fromX, fromZ, SQUARE));
        // Between two squares that both stand, there is nothing to see.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nextX = x + side.getStepX();
            int nextZ = z + side.getStepZ();
            boolean isInside = Math.min(nextX, nextZ) >= 0 && Math.max(nextX, nextZ) < MoldShapes.SQUARES_PER_SIDE;
            if (isInside && MoldShapes.isCarved(shape, nextX, nextZ)) {
                faces.put(side, face(side.getAxis() == Direction.Axis.X ? fromZ : fromX, TEXTURE_SIZE - HEIGHT, HEIGHT));
            }
        }
        return new BlockElement(new Vector3f(fromX, 0, fromZ), new Vector3f(fromX + SQUARE, HEIGHT, fromZ + SQUARE), faces, null, true);
    }

    private static BlockElementFace face(float u, float v, float height) {
        return new BlockElementFace(null, TINTED, "", new BlockFaceUV(new float[] {u, v, u + SQUARE, v + height}, 0));
    }

    /** A mold in the inventory, whose shape never changes. */
    private final class Item extends BakedModelWrapper<BakedModel> {
        private final int shape;

        Item(int shape) {
            super(MoldModel.this.originalModel);
            this.shape = shape;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return withSquares(super.getQuads(state, side, random), side, shape);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData data, @Nullable RenderType renderType) {
            return withSquares(super.getQuads(state, side, random, data, renderType), side, shape);
        }

        /** Otherwise the game would ask the empty tray directly. */
        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context,
                                         PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
