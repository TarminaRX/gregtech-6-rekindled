package gregtech.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.pipe.PipeArms;
import gregtech.pipe.PipeGeometry;
import gregtech.pipe.PipeGeometry.Surface;
import gregtech.registry.GTPipes;
import gregtech.registry.GTWires;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Draws a pipe or a wire with its arms. All of the same size and texture set share one of these, and it remembers every
 * shape it has drawn once.
 *
 * <p>A cable shows its metal only at open ends, with a ring of insulation around it.
 */
final class PipeModel extends BoxModel {
    private static final ModelProperty<Integer> ARMS = new ModelProperty<>();
    private static final int MATERIAL_TINT = 0;
    private static final int INSULATION_TINT = 1;
    private static final int INSULATION_COLOR = 0x404040;
    private static final int OPAQUE = 0xFF000000;

    /** What the JSON file of a model says, apart from its textures. */
    private record Unbaked(int diameter, boolean glowing, boolean insulated) implements IUnbakedGeometry<Unbaked> {
        static Unbaked read(JsonObject json, JsonDeserializationContext context) {
            return new Unbaked(GsonHelper.getAsInt(json, "diameter"), GsonHelper.getAsBoolean(json, "glowing"),
                    GsonHelper.getAsBoolean(json, "insulated", false));
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            return new PipeModel(this, context, sprites);
        }
    }

    private final int diameter;
    private final boolean glowing;
    private final @Nullable TextureAtlasSprite insulation;
    private final Map<Surface, TextureAtlasSprite> sprites = new EnumMap<>(Surface.class);
    private final Map<Integer, Shape> shapes = new ConcurrentHashMap<>();
    private final int armsOfItems;

    private PipeModel(Unbaked unbaked, IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
        super(context, sprites);
        diameter = unbaked.diameter;
        glowing = unbaked.glowing;
        insulation = unbaked.insulated ? sprites.apply(context.getMaterial("insulation")) : null;
        this.sprites.put(Surface.SIDE, sprites.apply(context.getMaterial("side")));
        this.sprites.put(Surface.OPEN_END, sprites.apply(context.getMaterial("open_end")));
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
        GTWires.wires().forEach(wire -> {
            int color = wire.get().type().color();
            event.register((state, level, pos, layer) -> layer == INSULATION_TINT ? INSULATION_COLOR : color, wire.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTPipes.fluidPipes().forEach(pipe -> {
            int color = OPAQUE | pipe.get().type().color();
            event.register((stack, layer) -> color, pipe.get());
        });
        GTWires.wires().forEach(wire -> {
            int color = wire.get().type().color();
            event.register((stack, layer) -> OPAQUE | (layer == INSULATION_TINT ? INSULATION_COLOR : color), wire.get());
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
        Shape shape = new Shape();
        for (PipeGeometry.Box box : PipeGeometry.boxes(diameter, arms)) {
            Vector3f from = new Vector3f(box.fromX(), box.fromY(), box.fromZ());
            Vector3f to = new Vector3f(box.toX(), box.toY(), box.toZ());
            box.faces().forEach((side, surface) -> {
                boolean isEnd = surface == Surface.OPEN_END;
                if (insulation == null || isEnd) {
                    shape.add(box.blockSideOf(side), face(from, to, side, sprites.get(surface), MATERIAL_TINT, glowing));
                }
                if (insulation != null) {
                    TextureAtlasSprite cover = isEnd ? insulation : sprites.get(Surface.SIDE);
                    shape.add(box.blockSideOf(side), face(from, to, side, cover, INSULATION_TINT, false));
                }
            });
        }
        return shape;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return !glowing;
    }
}
