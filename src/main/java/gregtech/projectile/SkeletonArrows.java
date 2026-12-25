package gregtech.projectile;

import gregtech.config.GTConfig;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.List;

/** One in 16 arrows of skeletons is one of ten materials, each with enchantments of its own. Tipped arrows of strays and the like stay as they are. */
final class SkeletonArrows {
    /** In the original's order, with the enchantments it names. */
    static final List<String> MATERIALS = List.of(
            "Steel", // Sharpness 2
            "AnnealedCopper", // Dissolving 5
            "AstralSilver", // Disjunction 5 and Werebane 5
            "BismuthBronze", // Bane of Arthropods 4
            "Platinum", // Smite 5
            "Netherite", // Fire Aspect 3
            "Efrine", // Fortune/Looting 2
            "Rubber", // Knockback 2
            "DamascusSteel", // Sharpness 5
            "Craponite"); // Werebane 10

    private SkeletonArrows() {}

    static void replace(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof Arrow arrow) || arrow.getClass() != Arrow.class) return;
        if (!(arrow.getOwner() instanceof AbstractSkeleton) || !arrow.getPickupItemStackOrigin().is(Items.ARROW)) return;
        ItemStack material = choose(event.getLevel().random);
        if (material.isEmpty()) return;
        event.getLevel().addFreshEntity(MaterialArrow.replacing(arrow, material));
        event.setCanceled(true);
    }

    /** Empty for the many that stay plain, or if the material has no arrows yet. */
    static ItemStack choose(RandomSource random) {
        int oneIn = GTConfig.Server.SKELETON_ARROWS.get();
        if (oneIn <= 0 || random.nextInt(oneIn) != 0) return ItemStack.EMPTY;
        String material = MATERIALS.get(random.nextInt(MATERIALS.size()));
        return MaterialItemLookup.stack(ProjectileForm.WOODEN_ARROW.formName(), MaterialCatalog.get().material(material), 1);
    }
}
