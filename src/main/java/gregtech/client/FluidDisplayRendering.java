package gregtech.client;

import gregtech.item.FluidDisplayItem;
import gregtech.registry.GTFluids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Draws fluid displays as a square of their fluid. */
final class FluidDisplayRendering {
    private static final int FLUID_LAYER = 0;
    private static final int NO_TINT = -1;

    private FluidDisplayRendering() {}

    static void useFluidTextures(ModelEvent.ModifyBakingResult event) {
        event.getModels().computeIfPresent(ModelResourceLocation.inventory(GTFluids.FLUID_DISPLAY.getId()),
                (id, model) -> new Model(model));
    }

    static void addTint(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> {
            FluidStack fluid = FluidDisplayItem.fluidIn(stack);
            if (layer != FLUID_LAYER || fluid.isEmpty()) return NO_TINT;
            return IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
        }, GTFluids.FLUID_DISPLAY);
    }

    private static final class Model extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides = new Overrides();

        Model(BakedModel fallback) {
            super(fallback);
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    private static final class Overrides extends ItemOverrides {
        private final Map<Fluid, BakedModel> models = new ConcurrentHashMap<>();

        @Override
        public BakedModel resolve(BakedModel fallback, ItemStack stack, @Nullable ClientLevel level,
                                  @Nullable LivingEntity holder, int seed) {
            FluidStack fluid = FluidDisplayItem.fluidIn(stack);
            if (fluid.isEmpty()) return fallback;
            return models.computeIfAbsent(fluid.getFluid(), key -> bake(fallback, key));
        }

        @SuppressWarnings("deprecation") // NeoForge's replacements are for models that depend on a block in the world.
        private static BakedModel bake(BakedModel fallback, Fluid fluid) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(IClientFluidTypeExtensions.of(fluid).getStillTexture());
            SimpleBakedModel.Builder builder = new SimpleBakedModel.Builder(
                    fallback.useAmbientOcclusion(), fallback.usesBlockLight(), fallback.isGui3d(),
                    fallback.getTransforms(), ItemOverrides.EMPTY);
            builder.particle(sprite);
            UnbakedGeometryHelper.bakeElements(
                    UnbakedGeometryHelper.createUnbakedItemElements(FLUID_LAYER, sprite),
                    material -> sprite, BlockModelRotation.X0_Y0).forEach(builder::addUnculledFace);
            return builder.build();
        }
    }
}
