package gregtech.tool;

import gregtech.GregTech;
import gregtech.tool.ToolProperties.Effect;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.Map;

/** Whoever has a head that exists as an item drops nothing else when a sense kills them. Players keep their other drops. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class Beheading {
    private static final Map<EntityType<?>, Item> HEADS = Map.of(
            EntityType.CREEPER, Items.CREEPER_HEAD,
            EntityType.ZOMBIE, Items.ZOMBIE_HEAD,
            EntityType.SKELETON, Items.SKELETON_SKULL,
            EntityType.WITHER_SKELETON, Items.WITHER_SKELETON_SKULL,
            // Newer than the original.
            EntityType.PIGLIN, Items.PIGLIN_HEAD);

    private Beheading() {}

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        ItemStack weapon = event.getSource().getWeaponItem();
        if (weapon == null || !event.getSource().isDirect() || !(weapon.getItem() instanceof MaterialToolItem tool)
                || !tool.properties().has(Effect.BEHEADS)) return;
        LivingEntity dead = event.getEntity();
        ItemStack head;
        if (dead instanceof Player player) {
            head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(player.getGameProfile()));
        } else if (HEADS.containsKey(dead.getType())) {
            head = new ItemStack(HEADS.get(dead.getType()));
            event.getDrops().clear();
        } else {
            return;
        }
        ItemEntity drop = new ItemEntity(dead.level(), dead.getX(), dead.getY(), dead.getZ(), head);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }
}
