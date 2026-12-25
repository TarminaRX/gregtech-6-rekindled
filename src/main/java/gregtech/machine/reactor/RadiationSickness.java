package gregtech.machine.reactor;

import gregtech.registry.GTReactors;
import gregtech.registry.GTDataComponents;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/** Makes players ill who have collected radiation, and irradiates those who carry something radioactive. */
@EventBusSubscriber(modid = "gregtech")
public final class RadiationSickness {
    private static final int TICKS_BETWEEN_ATTACKS = 50;
    private static final int TICKS_BETWEEN_SEARCHES = 120;
    private static final int ILLNESS_TICKS = 100;
    private static final int LOWEST_DOSE = 25;
    private static final int LOWEST_SEVERE_DOSE = 50;
    private static final int LOWEST_DEADLY_DOSE = 100;
    private static final List<Holder<MobEffect>> SEVERE_ILLNESSES = List.of(MobEffects.CONFUSION, MobEffects.HUNGER,
            MobEffects.MOVEMENT_SLOWDOWN, MobEffects.DIG_SLOWDOWN, MobEffects.WEAKNESS);

    private RadiationSickness() {}

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !player.isAlive()) return;
        if (player.level().getGameTime() % TICKS_BETWEEN_ATTACKS == 0) attack(player);
        if (player.tickCount % TICKS_BETWEEN_SEARCHES == 0) irradiateByInventory(player);
    }

    static void attack(Player player) {
        int dose = player.getData(GTReactors.RADIATION_DOSE);
        if (dose < LOWEST_DOSE) return;
        makeIll(player, dose >= LOWEST_DEADLY_DOSE ? MobEffects.WITHER : MobEffects.POISON, 0);
        if (dose < LOWEST_SEVERE_DOSE) return;
        int amplifier = (dose - LOWEST_SEVERE_DOSE) / LOWEST_DOSE;
        for (Holder<MobEffect> illness : SEVERE_ILLNESSES) makeIll(player, illness, Math.min(2, amplifier));
    }

    private static void makeIll(Player player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, ILLNESS_TICKS, amplifier));
    }

    /** What is in the hands and pockets, and what is worn. */
    static void irradiateByInventory(Player player) {
        if (player.hasInfiniteMaterials()) return;
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) Radiation.apply(player, Radiation.levelOf(stack), stack.getCount());
        for (ItemStack stack : inventory.armor) Radiation.apply(player, Radiation.levelOf(stack), stack.getCount());
        for (ItemStack stack : inventory.offhand) Radiation.apply(player, Radiation.levelOf(stack), stack.getCount());
    }

    /** Tools with a radioactive head irradiate whoever they hit. In the original that is an enchantment that comes with the material. */
    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity attacker) || attacker.level().isClientSide) return;
        ToolMaterials tool = attacker.getMainHandItem().get(GTDataComponents.TOOL_MATERIALS);
        if (tool != null) Radiation.apply(event.getEntity(), Radiation.levelOf(tool.head()), 1);
    }
}
