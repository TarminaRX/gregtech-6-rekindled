package gregtech.client;

import gregtech.GregTech;
import gregtech.block.building.BuildingKind;
import gregtech.paint.Painting;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.ConnectorFoam;
import gregtech.registry.GTBuildingBlocks;
import gregtech.wire.redstone.BareRedstoneWireBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** A pipe, wire or axle that can have foam around it. Fresh foam has holes to look through, dry foam hides everything. */
final class FoamedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Look> LOOK = new ModelProperty<>();
    private static final RenderType LAYER = RenderType.cutoutMipped();
    private static final int NOT_TINTED = -1;
    private static final float BLOCK = 16;
    private static final int OPAQUE = 0xFF000000;

    private record Look(int color, boolean isDry, boolean isOwned, boolean glows) {
        /** @param color of the foam, or of the paint on it */
        static Look of(ConnectorFoam foam, @Nullable Integer color) {
            return new Look(color == null ? BuildingKind.rgb(foam.color()) : color, foam.isDry(), foam.isOwned(), false);
        }

        String texture() {
            return "block/building/" + (isDry ? "" : "fresh_") + (isOwned ? "owned_" : "") + BuildingKind.FOAM.path();
        }
    }

    /** The six faces of each kind of foam, which all models share. */
    private record Faces(Function<Material, TextureAtlasSprite> sprites, Map<Look, BakedQuad[]> known) {
        List<BakedQuad> on(@Nullable Direction side, Look look) {
            return side == null ? List.of() : List.of(known.computeIfAbsent(look, this::bake)[side.ordinal()]);
        }

        private BakedQuad[] bake(Look look) {
            TextureAtlasSprite sprite = sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, GregTech.id(look.texture())));
            BakedQuad[] faces = new BakedQuad[Direction.values().length];
            for (Direction side : Direction.values()) {
                faces[side.ordinal()] = CoveredModel.colored(BoxModel.face(new Vector3f(0), new Vector3f(BLOCK), side, sprite, NOT_TINTED, look.glows),
                        OPAQUE | look.color);
            }
            return faces;
        }
    }

    private final Faces faces;

    private FoamedModel(BakedModel original, Faces faces) {
        super(original);
        this.faces = faces;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData original = super.getModelData(level, pos, state, data);
        ConnectorFoam foam = ConnectorFoam.at(level, pos);
        if (foam == null) return original;
        Look look = Look.of(foam, Painting.colorAt(level, pos, state));
        // Bare redstone wires do not show whose foam it is, but lumium shines through it.
        if (state.getBlock() instanceof BareRedstoneWireBlock wire) {
            look = new Look(look.color, foam.isDry(), false, wire.type().glows() && state.getValue(BareRedstoneWireBlock.POWER) > 0);
        }
        return original.derive().with(LOOK, look).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        Look look = data.get(LOOK);
        if (look == null) return super.getRenderTypes(state, random, data);
        return look.isDry ? ChunkRenderTypeSet.of(LAYER) : ChunkRenderTypeSet.union(super.getRenderTypes(state, random, data), ChunkRenderTypeSet.of(LAYER));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        Look look = data.get(LOOK);
        if (look == null) return super.getQuads(state, side, random, data, layer);
        if (look.isDry) return layer == null || layer == LAYER ? faces.on(side, look) : List.of();
        List<BakedQuad> quads = new ArrayList<>();
        if (layer == null || super.getRenderTypes(state, random, data).contains(layer)) quads.addAll(super.getQuads(state, side, random, data, layer));
        if (layer == null || layer == LAYER) quads.addAll(faces.on(side, look));
        return quads;
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        ConnectorFoam foam = stack.get(GTBuildingBlocks.FOAM_ON_ITEM);
        if (foam == null) return super.getRenderPasses(stack, fabulous);
        BakedModel cube = new Cube(originalModel, faces, Look.of(foam, Painting.colorOf(stack)));
        if (foam.isDry()) return List.of(cube);
        List<BakedModel> passes = new ArrayList<>(super.getRenderPasses(stack, fabulous));
        passes.add(cube);
        return passes;
    }

    /** Only the foam of an item. */
    private static final class Cube extends BakedModelWrapper<BakedModel> {
        private final Faces faces;
        private final Look look;

        Cube(BakedModel original, Faces faces, Look look) {
            super(original);
            this.faces = faces;
            this.look = look;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return faces.on(side, look);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            return faces.on(side, look);
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return List.of(Sheets.cutoutBlockSheet());
        }
    }

    @EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
    static final class Events {
        private Events() {}

        /** After others have replaced some of these models, and before covers are painted on. */
        @SubscribeEvent(priority = EventPriority.LOW)
        static void addFoam(ModelEvent.ModifyBakingResult event) {
            Faces faces = new Faces(event.getTextureGetter(), new ConcurrentHashMap<>());
            Map<BakedModel, BakedModel> foamed = new IdentityHashMap<>();
            BuiltInRegistries.BLOCK.stream().filter(ConnectorBlock.class::isInstance).forEach(block -> {
                block.getStateDefinition().getPossibleStates().forEach(state -> wrap(event, foamed, faces, BlockModelShaper.stateToModelLocation(state)));
                wrap(event, foamed, faces, ModelResourceLocation.inventory(BuiltInRegistries.BLOCK.getKey(block)));
            });
        }

        private static void wrap(ModelEvent.ModifyBakingResult event, Map<BakedModel, BakedModel> foamed, Faces faces, ModelResourceLocation location) {
            event.getModels().computeIfPresent(location, (id, model) -> foamed.computeIfAbsent(model, original -> new FoamedModel(original, faces)));
        }

        @SubscribeEvent
        static void describe(ItemTooltipEvent event) {
            ConnectorFoam foam = event.getItemStack().get(GTBuildingBlocks.FOAM_ON_ITEM);
            if (foam != null && foam.isOwned()) {
                event.getToolTip().add(Component.translatable("tooltip.gregtech.container.owner_controlled").withStyle(ChatFormatting.GOLD));
            }
        }
    }
}
