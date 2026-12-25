package gregtech.block.misc;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

import java.util.List;

/** What spikes of all shapes have in common. */
final class Spikes {
    private static final double SLOWDOWN = 0.1;

    private Spikes() {}

    static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(30, 5).requiresCorrectToolForDrops()
                .noOcclusion().isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false);
    }

    /** Small things go right through spikes and bars. */
    static boolean letsThrough(CollisionContext context) {
        if (!(context instanceof EntityCollisionContext entityContext)) return false;
        Entity entity = entityContext.getEntity();
        return entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof Projectile;
    }

    static void slowDown(Entity entity) {
        if (entity instanceof LivingEntity) entity.setDeltaMovement(entity.getDeltaMovement().multiply(new Vec3(SLOWDOWN, 1, SLOWDOWN)));
    }

    static void addTooltip(SpikeType type, boolean worksEverywhere, List<Component> lines) {
        type.tooltips().forEach(line -> lines.add(Component.translatable("tooltip.gregtech.spikes." + line).withStyle(ChatFormatting.GOLD)));
        if (worksEverywhere) lines.add(Component.translatable("tooltip.gregtech.spikes.all_directions").withStyle(ChatFormatting.AQUA));
    }
}
