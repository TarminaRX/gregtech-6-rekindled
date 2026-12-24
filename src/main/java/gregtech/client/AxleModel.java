package gregtech.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxlePictures;
import gregtech.machine.rotation.AxleRotation;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Draws an axle: a single box whose moving pictures show how it turns. All axles of the same size share one of these. */
final class AxleModel extends BoxModel {
    private static final int BLOCK = 16;
    private static final int TINTED = 0;

    private record Unbaked(int diameter) implements IUnbakedGeometry<Unbaked> {
        static Unbaked read(JsonObject json, JsonDeserializationContext context) {
            return new Unbaked(GsonHelper.getAsInt(json, "diameter"));
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            return new AxleModel(diameter, context, sprites);
        }
    }

    private record Look(Set<Direction> connections, AxleRotation rotation) {}

    /** As in the original, items show a straight piece. */
    private static final Look ITEM = new Look(EnumSet.of(Direction.NORTH, Direction.SOUTH), AxleRotation.NONE);

    private final int diameter;
    private final Map<String, TextureAtlasSprite> sprites = new HashMap<>();
    private final Map<Look, Shape> shapes = new ConcurrentHashMap<>();

    private AxleModel(int diameter, IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
        super(context, sprites);
        this.diameter = diameter;
        for (Axis axis : Axis.values()) {
            for (Direction side : Direction.values()) {
                for (AxleRotation rotation : AxleRotation.values()) {
                    this.sprites.computeIfAbsent(AxlePictures.on(side, axis, rotation), name -> sprites.apply(context.getMaterial(name)));
                }
            }
        }
    }

    static void addLoader(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GregTech.id("axle"), (IGeometryLoader<Unbaked>) Unbaked::read);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        return shapes.computeIfAbsent(state == null ? ITEM : lookOf(state), this::bake).on(side);
    }

    private static Look lookOf(BlockState state) {
        Set<Direction> connections = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) if (ConnectorBlock.isConnected(state, side)) connections.add(side);
        return new Look(connections, state.getValue(AxleBlock.ROTATION));
    }

    private Shape bake(Look look) {
        float margin = (BLOCK - diameter) / 2F;
        Vector3f from = new Vector3f(margin);
        Vector3f to = new Vector3f(BLOCK - margin);
        // One without connections looks like an upright one.
        Axis axis = Axis.Y;
        for (Direction side : look.connections) {
            axis = side.getAxis();
            boolean isUpper = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            (isUpper ? to : from).setComponent(axis.ordinal(), isUpper ? BLOCK : 0);
        }
        Shape shape = new Shape();
        for (Direction side : Direction.values()) {
            boolean isOnSide = diameter == BLOCK || look.connections.contains(side);
            TextureAtlasSprite sprite = sprites.get(AxlePictures.on(side, axis, look.rotation));
            shape.add(isOnSide ? side : null, face(from, to, side, sprite, TINTED, false));
        }
        return shape;
    }
}
