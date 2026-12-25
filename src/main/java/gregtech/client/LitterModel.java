package gregtech.client;

import gregtech.GregTech;
import gregtech.block.litter.LitterBlock;
import gregtech.block.litter.LitterShape;
import gregtech.block.litter.RockBlock;
import net.minecraft.client.Minecraft;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

/** Draws a rock or a stick in the shape of its place. A rock looks like the ground, and snow covers both. */
final class LitterModel extends BoxModel {
    private static final ModelProperty<Look> LOOK = new ModelProperty<>();
    private static final LitterShape SNOW = new LitterShape(0, 0, 16, 1, 16);
    private static final int NO_TINT = -1;

    private record Look(LitterShape shape, @Nullable Block ground, boolean inSnow) {}

    private record Unbaked() implements IUnbakedGeometry<Unbaked> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState modelState, ItemOverrides overrides) {
            return new LitterModel(context, sprites);
        }
    }

    private final TextureAtlasSprite snow;
    private final Map<Look, Shape> shapes = new ConcurrentHashMap<>();

    private LitterModel(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
        super(context, sprites);
        snow = sprites.apply(context.getMaterial("snow"));
    }

    static void addLoader(ModelEvent.RegisterGeometryLoaders event) {
        event.register(GregTech.id("litter"), (IGeometryLoader<Unbaked>) (json, context) -> new Unbaked());
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        if (!(state.getBlock() instanceof LitterBlock litter)) return data;
        Block ground = litter instanceof RockBlock ? groundOf(level.getBlockState(pos.below())) : null;
        return data.derive().with(LOOK, new Look(litter.shapeAt(pos), ground, LitterBlock.isInSnow(level, pos))).build();
    }

    /** What a rock looks like on top of something. */
    private static Block groundOf(BlockState below) {
        if (below.is(Blocks.NETHERRACK) || below.is(Blocks.NETHER_BRICKS) || below.is(BlockTags.SOUL_SPEED_BLOCKS)) return Blocks.NETHERRACK;
        if (below.is(Blocks.SANDSTONE) || below.is(Blocks.SAND)) return Blocks.SANDSTONE;
        if (below.is(Blocks.RED_SANDSTONE) || below.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE;
        if (below.is(Blocks.COBBLESTONE) || below.is(Blocks.GRAVEL)) return Blocks.COBBLESTONE;
        boolean isBare = below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.BASE_STONE_NETHER)
                || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.END_STONE) || below.is(Blocks.OBSIDIAN)
                || below.getBlockHolder().unwrapKey().filter(key -> key.location().getNamespace().equals(GregTech.MOD_ID)
                        && key.location().getPath().matches("(mossy_cobble|cobble|)stone/.*")).isPresent();
        if (isBare) return below.getBlock();
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.dimension() == Level.NETHER) return Blocks.NETHERRACK;
        return level != null && level.dimension() == Level.END ? Blocks.END_STONE : Blocks.STONE;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        Look look = data.get(LOOK);
        return look == null ? List.of() : shapes.computeIfAbsent(look, this::bake).on(side);
    }

    @SuppressWarnings("deprecation")
    private Shape bake(Look look) {
        Shape shape = new Shape();
        TextureAtlasSprite sprite = look.inSnow() ? snow : look.ground() == null ? getParticleIcon()
                : Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(look.ground().defaultBlockState());
        addBox(shape, look.shape(), sprite);
        if (look.inSnow()) addBox(shape, SNOW, snow);
        return shape;
    }

    private static void addBox(Shape shape, LitterShape box, TextureAtlasSprite sprite) {
        Vector3f from = new Vector3f(box.minX(), 0, box.minZ());
        Vector3f to = new Vector3f(box.maxX(), box.maxY(), box.maxZ());
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN) shape.add(null, face(from, to, side, sprite, NO_TINT, false));
        }
    }
}
