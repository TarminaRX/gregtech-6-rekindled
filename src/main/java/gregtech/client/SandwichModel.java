package gregtech.client;

import gregtech.GregTech;
import gregtech.food.sandwich.Sandwich;
import gregtech.food.sandwich.SandwichBlockEntity;
import gregtech.food.sandwich.SandwichItem;
import gregtech.food.sandwich.SandwichLayer;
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
import net.minecraft.world.inventory.InventoryMenu;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Draws a sandwich, one ingredient above the other. */
final class SandwichModel extends BoxModel {
    private static final ModelProperty<List<SandwichLayer>> LOOK = new ModelProperty<>();
    private static final int BLOCK = 16;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;
    /** The two gaps between four slices of something. */
    private static final float[][] SLICES = {{1, 1}, {1, 9}, {9, 1}, {9, 9}};
    private static final float SLICE = 6;
    /** Keeps sauces that run down over each other from flickering, the lower ones further out. */
    private static final float SPREAD_DISTANCE = 0.008F;

    /** Its file only names the picture of its splinters. */
    private record Unbaked() implements IUnbakedGeometry<Unbaked> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            Map<String, TextureAtlasSprite> pictures = new HashMap<>();
            for (SandwichLayer layer : SandwichLayer.all()) {
                for (String side : List.of("top", "sides")) {
                    String name = layer.texture() + "_" + side;
                    pictures.computeIfAbsent(name, added -> sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, GregTech.id("block/sandwich/" + added))));
                }
            }
            return new SandwichModel(context, sprites, pictures, List.of());
        }
    }

    /** Lets an item show what is on it. */
    private final class WithIngredients extends ItemOverrides {
        private final Map<List<SandwichLayer>, SandwichModel> models = new ConcurrentHashMap<>();

        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            return models.computeIfAbsent(SandwichItem.contentsOf(stack).look(), look -> new SandwichModel(context, sprites, pictures, look));
        }
    }

    private final IGeometryBakingContext context;
    private final Function<Material, TextureAtlasSprite> sprites;
    private final Map<String, TextureAtlasSprite> pictures;
    /** What it shows if there is no block. */
    private final List<SandwichLayer> lookOfItem;
    private final ItemOverrides overrides = new WithIngredients();
    private final Map<List<SandwichLayer>, Shape> shapes = new ConcurrentHashMap<>();

    private SandwichModel(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, Map<String, TextureAtlasSprite> pictures, List<SandwichLayer> lookOfItem) {
        super(context, sprites);
        this.context = context;
        this.sprites = sprites;
        this.pictures = pictures;
        this.lookOfItem = lookOfItem;
    }

    static void addLoader(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GregTech.id("sandwich"), (IGeometryLoader<Unbaked>) (json, context) -> new Unbaked());
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return level.getBlockEntity(pos) instanceof SandwichBlockEntity entity ? data.derive().with(LOOK, entity.sandwich().look()).build() : data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        List<SandwichLayer> look = data.get(LOOK);
        return shapes.computeIfAbsent(look == null ? lookOfItem : look, this::bake).on(side);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    private Shape bake(List<SandwichLayer> look) {
        Shape shape = new Shape();
        for (int height = 0; height < Math.min(look.size(), Sandwich.MOST); height++) {
            SandwichLayer layer = look.get(height);
            if (layer == null) continue;
            float top = height + layer.thickness();
            switch (layer.shape()) {
                case FOUR_SLICES -> {
                    for (float[] corner : SLICES) add(shape, layer, corner[0], corner[1], SLICE, height, top);
                }
                case SPREAD -> addSpread(shape, layer, height == 0 ? null : look.get(height - 1), height, top);
                default -> addCentered(shape, layer, layer.shape().margin(), height, top);
            }
        }
        return shape;
    }

    /** Runs down to the plate if what is below leaves room at the edge. */
    private void addSpread(Shape shape, SandwichLayer layer, @Nullable SandwichLayer below, int height, float top) {
        if (height == 0) {
            addCentered(shape, layer, layer.shape().margin(), height, top);
            return;
        }
        float outwards = (Sandwich.MOST - height) * SPREAD_DISTANCE;
        boolean isNarrowBelow = below != null && switch (below.shape()) {
            case MEDIUM, SMALL, FOUR_SLICES, SPREAD -> true;
            default -> false;
        };
        if (isNarrowBelow) addCentered(shape, layer, 2 - outwards, 0.5F, top);
        else addCentered(shape, layer, 1 - outwards, height - 0.5F, top);
    }

    private void addCentered(Shape shape, SandwichLayer layer, float margin, float bottom, float top) {
        add(shape, layer, margin, margin, BLOCK - 2 * margin, bottom, top);
    }

    private void add(Shape shape, SandwichLayer layer, float x, float z, float width, float bottom, float top) {
        Vector3f from = new Vector3f(x, bottom, z);
        Vector3f to = new Vector3f(x + width, top, z + width);
        for (Direction side : Direction.values()) {
            TextureAtlasSprite sprite = pictures.get(layer.texture() + (side.getAxis().isVertical() ? "_top" : "_sides"));
            shape.add(null, CoveredModel.colored(face(from, to, side, sprite, NO_TINT, false), OPAQUE | layer.color()));
        }
    }
}
