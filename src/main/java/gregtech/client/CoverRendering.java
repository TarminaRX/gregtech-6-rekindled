package gregtech.client;

import gregtech.GregTech;
import gregtech.cover.Cover;
import gregtech.cover.CoverHosts;
import gregtech.registry.GTCovers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.IdentityHashMap;
import java.util.Map;

/** Draws covers on blocks and tells what they are good for. */
final class CoverRendering {
    private CoverRendering() {}

    @EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
    static final class Models {
        private Models() {}

        /** Last in line, because others replace some of these models. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        static void addCovers(ModelEvent.ModifyBakingResult event) {
            Map<BakedModel, BakedModel> covered = new IdentityHashMap<>();
            BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof EntityBlock && CoverHosts.isHost(block))
                    .flatMap(block -> block.getStateDefinition().getPossibleStates().stream())
                    .forEach(state -> event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                            (location, model) -> covered.computeIfAbsent(model, original -> new CoveredModel(original, event.getTextureGetter()))));
        }
    }

    @EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
    static final class Tooltips {
        private Tooltips() {}

        @SubscribeEvent
        static void describeCovers(ItemTooltipEvent event) {
            Cover cover = GTCovers.find(event.getItemStack());
            if (cover != null) cover.describe(event.getItemStack(), line -> event.getToolTip().add(line.copy().withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
