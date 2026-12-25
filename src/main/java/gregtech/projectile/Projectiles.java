package gregtech.projectile;

import gregtech.GregTech;
import gregtech.registry.GTMaterialItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Arrows and bullets of materials, and what shoots them apart from guns. */
public final class Projectiles {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, GregTech.MOD_ID);
    /** The original tracks them 160 blocks far. */
    private static final int TRACKING_CHUNKS = 10;
    private static final int UPDATE_INTERVAL = 20;

    public static final DeferredHolder<EntityType<?>, EntityType<MaterialArrow>> ARROW = ENTITIES.register("arrow", () ->
            EntityType.Builder.<MaterialArrow>of(MaterialArrow::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F)
                    .clientTrackingRange(TRACKING_CHUNKS).updateInterval(UPDATE_INTERVAL).build("arrow"));

    private Projectiles() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(Projectiles::registerDispensing);
        NeoForge.EVENT_BUS.addListener(BowShooting::preferMaterialArrows);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BowShooting::shoot);
        NeoForge.EVENT_BUS.addListener(SkeletonArrows::replace);
        NeoForge.EVENT_BUS.addListener(Stabbing::useUp);
        NeoForge.EVENT_BUS.addListener(BulletTooltip::add);
    }

    private static void registerDispensing(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            for (ProjectileForm form : ProjectileForm.values()) {
                if (!form.dispensable()) continue;
                GTMaterialItems.ofForm(form.form()).forEach(item -> {
                    if (!item.get().material().name().equals(ProjectileForm.EMPTY)) DispenserBlock.registerBehavior(item.get(), new ArrowDispensing(form));
                });
            }
        });
    }
}
