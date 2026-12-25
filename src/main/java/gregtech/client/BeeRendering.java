package gregtech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import gregtech.GregTech;
import gregtech.bee.BeeStage;
import gregtech.bee.BumbliaryMenu;
import gregtech.bee.HiveBlockEntity;
import gregtech.bee.HiveLayout;
import gregtech.registry.GTBees;
import gregtech.resource.BeeAssets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Puts bumblebees together from a few pictures, colours hives and bumbliaries, and shows what is in them. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class BeeRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;

    private BeeRendering() {}

    @SubscribeEvent
    static void addOverlays(ModelEvent.RegisterAdditional event) {
        Stream.of(BeeStage.values()).flatMap(stage -> BeeAssets.overlays(stage).stream()).distinct()
                .forEach(overlay -> event.register(ModelResourceLocation.standalone(overlay)));
    }

    /** Only drones and the overlays keep a shape of their own, which makes 84 instead of 640. */
    @SubscribeEvent
    static void shareModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        GTBees.bees().forEach(bee -> {
            List<ResourceLocation> overlays = BeeAssets.overlays(bee.get().stage());
            if (overlays.isEmpty()) return;
            List<BakedModel> layers = new ArrayList<>();
            layers.add(models.get(ModelResourceLocation.inventory(bee.getId().withPath(path -> path.substring(0, path.lastIndexOf('/') + 1) + BeeStage.DRONE.path()))));
            overlays.forEach(overlay -> layers.add(models.get(ModelResourceLocation.standalone(overlay))));
            models.put(ModelResourceLocation.inventory(bee.getId()), new Layers(layers));
        });
    }

    /** Several flat pictures in the same place. The first one says how it is held. */
    private static final class Layers extends BakedModelWrapper<BakedModel> {
        private final List<BakedModel> layers;

        private Layers(List<BakedModel> layers) {
            super(layers.getFirst());
            this.layers = List.copyOf(layers);
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return layers;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }
    }

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTBees.bumbliaries().forEach(block -> event.register((state, level, pos, layer) -> layer == 0 ? OPAQUE | block.get().color() : NO_TINT, block.get()));
        event.register((state, level, pos, layer) -> level != null && pos != null && level.getBlockEntity(pos) instanceof HiveBlockEntity hive
                ? OPAQUE | hive.color() : NO_TINT, GTBees.HIVE.get());
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTBees.bumbliaries().forEach(block -> event.register((stack, layer) -> layer == 0 ? OPAQUE | block.get().color() : NO_TINT, block));
        event.register((stack, layer) -> OPAQUE | stack.getOrDefault(GTBees.HIVE_COLOR, HiveBlockEntity.WHITE), GTBees.HIVE);
    }

    @SubscribeEvent
    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTBees.BUMBLIARY_MENU.get(), Screen::new);
    }

    /** The original has no room for any text. */
    private static final class Screen extends AbstractContainerScreen<BumbliaryMenu> {
        private final ResourceLocation texture;

        private Screen(BumbliaryMenu menu, Inventory playerInventory, Component title) {
            super(menu, playerInventory, title);
            texture = GregTech.id("textures/gui/machine/" + (menu.layout() == HiveLayout.ADVANCED ? "advanced_bumbliary" : "bumbliary") + ".png");
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            renderTooltip(graphics, mouseX, mouseY);
        }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        }

        @Override
        protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}
    }
}
