package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.rotation.GearSet;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.machine.rotation.GearboxLook;
import gregtech.registry.GTDataComponents;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Draws a gearbox with its gears and its axle, on every side the ones that are there. */
final class GearboxModel extends BoxModel {
    private static final ModelProperty<GearboxLook> LOOK = new ModelProperty<>();
    private static final Vector3f FROM = new Vector3f(0);
    private static final Vector3f TO = new Vector3f(16);
    private static final int TINTED = 0;

    /** Its file says nothing but the textures. */
    private record Unbaked() implements IUnbakedGeometry<Unbaked> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            return new GearboxModel(new Sprites(sprites.apply(context.getMaterial("box")), sprites.apply(context.getMaterial("box_with_axle")),
                    sprites.apply(context.getMaterial("gear")), sprites.apply(context.getMaterial("gear_clockwise")),
                    sprites.apply(context.getMaterial("gear_counterclockwise"))), context, sprites, GearSet.EMPTY);
        }
    }

    private record Sprites(TextureAtlasSprite box, TextureAtlasSprite boxWithAxle, TextureAtlasSprite gear,
                           TextureAtlasSprite gearClockwise, TextureAtlasSprite gearCounterclockwise) {}

    private final Sprites sprites;
    /** What it shows if there is no block, and so nothing that knows its gears. */
    private final GearboxLook lookOfItem;
    private final ItemOverrides overrides;
    private final Map<GearboxLook, Shape> shapes = new ConcurrentHashMap<>();

    private GearboxModel(Sprites sprites, IGeometryBakingContext context, Function<Material, TextureAtlasSprite> allSprites, GearSet partsOfItem) {
        super(context, allSprites);
        this.sprites = sprites;
        this.lookOfItem = GearboxLook.of(partsOfItem);
        this.overrides = new WithGears(parts -> new GearboxModel(sprites, context, allSprites, parts));
    }

    static void addLoader(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GregTech.id("gearbox"), (IGeometryLoader<Unbaked>) (json, context) -> new Unbaked());
    }

    /** Gives an item the gears that are in it. */
    private static final class WithGears extends ItemOverrides {
        private final Function<GearSet, GearboxModel> factory;
        private final Map<GearSet, GearboxModel> models = new ConcurrentHashMap<>();

        private WithGears(Function<GearSet, GearboxModel> factory) {
            this.factory = factory;
        }

        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            GearSet parts = stack.get(GTDataComponents.GEARS);
            return parts == null ? model : models.computeIfAbsent(parts, factory);
        }
    }

    /** Only this method can see the block entity. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return level.getBlockEntity(pos) instanceof GearboxBlockEntity gearbox
                ? data.derive().with(LOOK, gearbox.look()).build() : data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        GearboxLook look = data.get(LOOK);
        return shapes.computeIfAbsent(look == null ? lookOfItem : look, this::bake).on(side);
    }

    private Shape bake(GearboxLook look) {
        Shape shape = new Shape();
        for (Direction side : Direction.values()) {
            shape.add(side, face(FROM, TO, side, look.parts().hasAxle(side) ? sprites.boxWithAxle : sprites.box, TINTED, false));
            if (look.parts().hasGear(side)) shape.add(side, face(FROM, TO, side, gearOn(side, look), TINTED, false));
        }
        return shape;
    }

    private TextureAtlasSprite gearOn(Direction side, GearboxLook look) {
        if (!look.isMoving()) return sprites.gear;
        return look.isClockwise(side) ? sprites.gearClockwise : sprites.gearCounterclockwise;
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }
}
