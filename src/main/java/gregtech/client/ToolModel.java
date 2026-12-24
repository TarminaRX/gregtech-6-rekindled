package gregtech.client;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTDataComponents;
import gregtech.resource.MaterialAssets;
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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Combines the model of a handle with the model of a head when a tool is drawn.
 *
 * <p>Materials differ in the texture and not only in tint, so there are too many combinations to prepare all of them.
 */
final class ToolModel extends BakedModelWrapper<BakedModel> {
    private static final MaterialForm HANDLE = MaterialCatalog.get().form("stick");
    /** The handle uses the tint indices 0 and 1, so those of the head move behind them. */
    private static final int LAYERS_PER_PART = 2;

    private final ItemOverrides overrides;

    /** @param fallback model for tools without materials, which also decides how a tool is held */
    ToolModel(BakedModel fallback, MaterialForm headForm, Map<ModelResourceLocation, BakedModel> models) {
        super(fallback);
        overrides = new Overrides(headForm, models);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    @SuppressWarnings("deprecation") // NeoForge's replacements are for models that depend on a block in the world.
    private static final class Overrides extends ItemOverrides {
        private record Parts(ModelResourceLocation handle, ModelResourceLocation head) {}

        private final Map<Parts, BakedModel> combinations = new ConcurrentHashMap<>();
        private final MaterialForm headForm;
        private final Map<ModelResourceLocation, BakedModel> models;

        Overrides(MaterialForm headForm, Map<ModelResourceLocation, BakedModel> models) {
            this.headForm = headForm;
            this.models = models;
        }

        @Override
        public BakedModel resolve(BakedModel fallback, ItemStack tool, @Nullable ClientLevel level,
                                  @Nullable LivingEntity holder, int seed) {
            ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
            if (materials == null) return fallback;
            Parts parts = new Parts(
                    ModelResourceLocation.standalone(MaterialAssets.sharedModel(HANDLE, materials.handle())),
                    ModelResourceLocation.standalone(MaterialAssets.sharedModel(headForm, materials.head())));
            return combinations.computeIfAbsent(parts, key -> combine(fallback, key));
        }

        private BakedModel combine(BakedModel fallback, Parts parts) {
            BakedModel head = models.get(parts.head);
            SimpleBakedModel.Builder builder = new SimpleBakedModel.Builder(
                    fallback.useAmbientOcclusion(), fallback.usesBlockLight(), fallback.isGui3d(),
                    fallback.getTransforms(), ItemOverrides.EMPTY);
            builder.particle(head.getParticleIcon());
            addPart(builder, models.get(parts.handle), 0);
            addPart(builder, head, LAYERS_PER_PART);
            return builder.build();
        }

        private static void addPart(SimpleBakedModel.Builder builder, BakedModel part, int firstLayer) {
            for (BakedQuad quad : part.getQuads(null, null, RandomSource.create())) {
                builder.addUnculledFace(new BakedQuad(quad.getVertices(), quad.getTintIndex() + firstLayer,
                        quad.getDirection(), quad.getSprite(), quad.isShade()));
            }
        }
    }
}
