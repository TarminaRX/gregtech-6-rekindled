package gregtech.client;

import gregtech.registry.GTDataComponents;
import gregtech.resource.ToolAssets;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolMaterials;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Puts the models of all layers of a tool together when it is drawn.
 *
 * <p>Materials differ in the texture and not only in tint, so there are too many combinations to prepare all of them.
 */
final class ToolModel extends BakedModelWrapper<BakedModel> {
    /** Each layer has a tinted picture and an untinted one above it, so it uses two tint indices. */
    static final int PICTURES_PER_LAYER = 2;

    private final ItemOverrides overrides;

    /** @param fallback model for tools without materials, which also decides how a tool is held */
    ToolModel(BakedModel fallback, List<ToolLayer> layers, Map<ModelResourceLocation, BakedModel> models) {
        super(fallback);
        overrides = new Overrides(layers, models);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    @SuppressWarnings("deprecation") // NeoForge's replacements are for models that depend on a block in the world.
    private static final class Overrides extends ItemOverrides {
        private final Map<List<ModelResourceLocation>, BakedModel> combinations = new ConcurrentHashMap<>();
        private final List<ToolLayer> layers;
        private final Map<ModelResourceLocation, BakedModel> models;

        Overrides(List<ToolLayer> layers, Map<ModelResourceLocation, BakedModel> models) {
            this.layers = layers;
            this.models = models;
        }

        @Override
        public BakedModel resolve(BakedModel fallback, ItemStack tool, @Nullable ClientLevel level,
                                  @Nullable LivingEntity holder, int seed) {
            ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
            if (materials == null) return fallback;
            List<ModelResourceLocation> parts = layers.stream()
                    .map(layer -> isVisible(tool, layer) ? ModelResourceLocation.standalone(ToolAssets.modelOf(layer, materials)) : null)
                    .toList();
            return combinations.computeIfAbsent(parts, key -> combine(fallback, key));
        }

        /** An electric tool without power shows nothing but its handle, if it has one. */
        private boolean isVisible(ItemStack tool, ToolLayer layer) {
            return layer.part() != ToolLayer.Part.HEAD || layers.size() == 1
                    || !(tool.getItem() instanceof MaterialToolItem item) || item.isUsable(tool);
        }

        /** @param parts null for those that cannot be seen. The last one always can */
        private BakedModel combine(BakedModel fallback, List<ModelResourceLocation> parts) {
            SimpleBakedModel.Builder builder = new SimpleBakedModel.Builder(
                    fallback.useAmbientOcclusion(), fallback.usesBlockLight(), fallback.isGui3d(),
                    fallback.getTransforms(), ItemOverrides.EMPTY);
            builder.particle(models.get(parts.getLast()).getParticleIcon());
            for (int layer = 0; layer < parts.size(); layer++) {
                if (parts.get(layer) != null) addLayer(builder, models.get(parts.get(layer)), layer * PICTURES_PER_LAYER);
            }
            return builder.build();
        }

        private static void addLayer(SimpleBakedModel.Builder builder, BakedModel part, int firstTintIndex) {
            for (BakedQuad quad : part.getQuads(null, null, RandomSource.create())) {
                builder.addUnculledFace(new BakedQuad(quad.getVertices(), quad.getTintIndex() + firstTintIndex,
                        quad.getDirection(), quad.getSprite(), quad.isShade()));
            }
        }
    }
}
