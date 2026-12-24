package gregtech.client;

import gregtech.fluid.FluidDefinition;
import gregtech.registry.GTFluids;
import gregtech.resource.FluidAssets;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Tells the game which texture and tint each fluid has. */
final class FluidRendering {
    private static final int OPAQUE = 0xFF000000;

    private FluidRendering() {}

    static void addTextures(RegisterClientExtensionsEvent event) {
        GTFluids.own().forEach(fluid ->
                event.registerFluidType(new Look(fluid.get().definition()), fluid.get().getFluidType()));
    }

    private record Look(ResourceLocation texture, int tint) implements IClientFluidTypeExtensions {
        Look(FluidDefinition fluid) {
            this(FluidAssets.textureOf(fluid), OPAQUE | fluid.color());
        }

        @Override
        public ResourceLocation getStillTexture() {
            return texture;
        }

        /** The original has no flowing version either. */
        @Override
        public ResourceLocation getFlowingTexture() {
            return texture;
        }

        @Override
        public int getTintColor() {
            return tint;
        }
    }
}
