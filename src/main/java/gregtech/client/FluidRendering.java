package gregtech.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import gregtech.fluid.StoredFluid;
import gregtech.fluid.world.WorldFluid;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.registry.GTFluids;
import gregtech.resource.FluidAssets;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Tells the game which texture and tint each fluid has. */
final class FluidRendering {
    private static final int OPAQUE = 0xFF000000;

    private FluidRendering() {}

    static void addTextures(RegisterClientExtensionsEvent event) {
        GTFluids.own().forEach(fluid -> event.registerFluidType(lookOf(fluid.get()), fluid.get().getFluidType()));
    }

    /** All of them are translucent in the world. */
    static void showInWorld(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (WorldFluidKind kind : WorldFluidKind.values()) {
                ItemBlockRenderTypes.setRenderLayer(kind.source(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(kind.flowing(), RenderType.translucent());
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderBlockScreenEffectEvent effect) -> SwampView.tint(effect));
    }

    private static IClientFluidTypeExtensions lookOf(StoredFluid fluid) {
        ResourceLocation texture = FluidAssets.textureOf(fluid.definition());
        int tint = OPAQUE | fluid.definition().color();
        if (!(fluid instanceof WorldFluid world)) return new Look(texture, tint);
        return switch (world.kind()) {
            case SEA, RIVER, SWAMP -> new WaterLook(world.kind(), texture, tint);
            case NATURAL_GAS -> new GasLook(texture, tint);
            default -> new Look(texture, tint);
        };
    }

    private record Look(ResourceLocation texture, int tint) implements IClientFluidTypeExtensions {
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

    private record GasLook(ResourceLocation texture, int tint) implements IClientFluidTypeExtensions {
        @Override
        public ResourceLocation getStillTexture() {
            return texture;
        }

        @Override
        public ResourceLocation getFlowingTexture() {
            return texture;
        }

        @Override
        public int getTintColor() {
            return tint;
        }

        @Override
        public boolean renderFluid(FluidState fluid, BlockAndTintGetter level, BlockPos pos, VertexConsumer buffer, BlockState state) {
            GasShape.draw(fluid, level, pos, buffer, texture);
            return true;
        }
    }

    /** In the world it looks like the water of vanilla, in a tank like the original's picture. */
    private record WaterLook(WorldFluidKind kind, ResourceLocation texture, int tint) implements IClientFluidTypeExtensions {
        private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still");
        private static final ResourceLocation FLOWING = ResourceLocation.withDefaultNamespace("block/water_flow");
        private static final ResourceLocation OVERLAY = ResourceLocation.withDefaultNamespace("block/water_overlay");
        // The original tints a blue picture. That of today is grey, so these are its tints times blue.
        private static final int SEA_COLOR = 0xFF2F58AB;
        private static final int SWAMP_COLOR = 0xFF007600;
        private static final int SWAMP_EDGE_COLOR = 0xFF187656;

        @Override
        public ResourceLocation getStillTexture() {
            return texture;
        }

        @Override
        public ResourceLocation getFlowingTexture() {
            return texture;
        }

        @Override
        public int getTintColor() {
            return tint;
        }

        @Override
        public ResourceLocation getStillTexture(FluidState state, BlockAndTintGetter level, BlockPos pos) {
            return STILL;
        }

        @Override
        public ResourceLocation getFlowingTexture(FluidState state, BlockAndTintGetter level, BlockPos pos) {
            return FLOWING;
        }

        @Override
        public ResourceLocation getOverlayTexture(FluidState state, BlockAndTintGetter level, BlockPos pos) {
            return OVERLAY;
        }

        @Override
        public int getTintColor(FluidState state, BlockAndTintGetter level, BlockPos pos) {
            return switch (kind) {
                case SEA -> SEA_COLOR;
                case SWAMP -> SwampView.touchesOtherWater(level, pos) ? SWAMP_EDGE_COLOR : SWAMP_COLOR;
                default -> OPAQUE | BiomeColors.getAverageWaterColor(level, pos);
            };
        }
    }
}
