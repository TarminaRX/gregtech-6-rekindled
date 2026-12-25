package gregtech.client;

import gregtech.GregTech;
import gregtech.projectile.MaterialArrow;
import gregtech.projectile.Projectiles;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Arrows of materials look all alike in flight, as in the original. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class ProjectileRendering {
    static final ResourceLocation ARROW = GregTech.id("textures/entity/arrow.png");

    private ProjectileRendering() {}

    @SubscribeEvent
    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Projectiles.ARROW.get(), Renderer::new);
    }

    private static final class Renderer extends ArrowRenderer<MaterialArrow> {
        Renderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ResourceLocation getTextureLocation(MaterialArrow arrow) {
            return ARROW;
        }
    }
}
