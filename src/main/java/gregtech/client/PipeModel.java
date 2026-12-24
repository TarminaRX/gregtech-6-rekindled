package gregtech.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.pipe.PipeArms;
import gregtech.pipe.PipeGeometry;
import gregtech.pipe.PipeGeometry.Surface;
import gregtech.registry.GTPipes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Draws a pipe with its arms. All pipes of the same size and texture set share one of these, and it remembers every
 * shape it has drawn once.
 */
final class PipeModel implements IDynamicBakedModel {
    private static final ModelProperty<Integer> ARMS = new ModelProperty<>();
    private static final int TINTED = 0;
    private static final int OPAQUE = 0xFF000000;
    private static final int FULL_LIGHT = 15;

    /** What the JSON file of a model says, apart from its textures. */
    private record Unbaked(int diameter, boolean glowing) implements IUnbakedGeometry<Unbaked> {
        static Unbaked read(JsonObject json, JsonDeserializationContext context) {
            return new Unbaked(GsonHelper.getAsInt(json, "diameter"), GsonHelper.getAsBoolean(json, "glowing"));
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            return new PipeModel(this, context, sprites);
        }
    }

    /** The visible faces for one shape, by the side of the block that can hide them. */
    private record Shape(Map<Direction, List<BakedQuad>> onSides, List<BakedQuad> inside) {
        List<BakedQuad> on(@Nullable Direction side) {
            return side == null ? inside : onSides.getOrDefault(side, List.of());
        }
    }

    private final int diameter;
    private final boolean glowing;
    private final Map<Surface, TextureAtlasSprite> sprites = new EnumMap<>(Surface.class);
    private final ItemTransforms transforms;
    private final ChunkRenderTypeSet blockRenderTypes;
    private final List<RenderType> itemRenderTypes;
    private final Map<Integer, Shape> shapes = new ConcurrentHashMap<>();
    private final int armsOfItems;

    private PipeModel(Unbaked unbaked, IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
        diameter = unbaked.diameter;
        glowing = unbaked.glowing;
        this.sprites.put(Surface.SIDE, sprites.apply(context.getMaterial("side")));
        this.sprites.put(Surface.OPEN_END, sprites.apply(context.getMaterial("open_end")));
        transforms = context.getTransforms();
        RenderTypeGroup renderTypes = context.getRenderType(context.getRenderTypeHint());
        blockRenderTypes = ChunkRenderTypeSet.of(renderTypes.block());
        itemRenderTypes = List.of(renderTypes.entity());
        // As in the original, items show a straight piece.
        armsOfItems = PipeArms.arm(Direction.NORTH, diameter, false) | PipeArms.arm(Direction.SOUTH, diameter, false);
    }

    static void addLoader(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GregTech.id("pipe"), (IGeometryLoader<Unbaked>) Unbaked::read);
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTPipes.fluidPipes().forEach(pipe -> {
            int color = pipe.get().type().color();
            event.register((state, level, pos, layer) -> color, pipe.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTPipes.fluidPipes().forEach(pipe -> {
            int color = OPAQUE | pipe.get().type().color();
            event.register((stack, layer) -> color, pipe.get());
        });
    }

    /** The arms depend on the neighbours, which only this method can see. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return data.derive().with(ARMS, PipeArms.find(level, pos, state)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        Integer known = data.get(ARMS);
        int arms = known != null ? known : state == null ? armsOfItems : PipeArms.unattached(state);
        return shapes.computeIfAbsent(arms, this::bake).on(side);
    }

    private Shape bake(int arms) {
        Shape shape = new Shape(new EnumMap<>(Direction.class), new ArrayList<>());
        for (PipeGeometry.Box box : PipeGeometry.boxes(diameter, arms)) {
            Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
            box.faces().forEach((side, surface) ->
                    faces.put(side, new BlockElementFace(null, TINTED, "", new BlockFaceUV(null, 0))));
            BlockElement element = new BlockElement(new Vector3f(box.fromX(), box.fromY(), box.fromZ()),
                    new Vector3f(box.toX(), box.toY(), box.toZ()), faces, null, true,
                    glowing ? new ExtraFaceData(0xFFFFFFFF, FULL_LIGHT, FULL_LIGHT, false) : ExtraFaceData.DEFAULT);
            faces.forEach((side, face) -> {
                BakedQuad quad = UnbakedGeometryHelper.bakeElementFace(
                        element, face, sprites.get(box.faces().get(side)), side, BlockModelRotation.X0_Y0);
                Direction blockSide = box.blockSideOf(side);
                (blockSide == null ? shape.inside : shape.onSides.computeIfAbsent(blockSide, key -> new ArrayList<>())).add(quad);
            });
        }
        return shape;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return blockRenderTypes;
    }

    @Override
    public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
        return itemRenderTypes;
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon() {
        return sprites.get(Surface.SIDE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemTransforms getTransforms() {
        return transforms;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return !glowing;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }
}
