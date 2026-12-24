package gregtech.recipe;

import gregtech.GregTech;
import gregtech.registry.GTFluids;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/**
 * A potion or medicine that a bath puts into food. Like in the original, nothing tells whoever eats it.
 *
 * <p>The effect is in the item's custom data, under the original's name. Minecraft's own food component would work too,
 * but it does not compare effects by value, so that such food would no longer stack once the world was saved.
 *
 * @param fluid     its name in the original
 * @param ticks     how long the effect lasts
 * @param amplifier one less than the level that players see
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
record BathPotions(String fluid, Holder<MobEffect> effect, int ticks, int amplifier) {
    static final int AMOUNT = 250;
    private static final String KEY = "gt.effects";
    private static final int CHANCE = 90;
    private static final int CERTAIN = 100;

    private static final List<BathPotions> ALL = List.of(
            new BathPotions("medicine.heal", MobEffects.REGENERATION, 120, 4),
            new BathPotions("medicine.laxative", MobEffects.HUNGER, 300, 10),
            new BathPotions("potion.damage", MobEffects.HARM, 1, 0),
            new BathPotions("potion.damage.strong", MobEffects.HARM, 1, 1),
            new BathPotions("potion.health", MobEffects.HEAL, 1, 0),
            new BathPotions("potion.health.strong", MobEffects.HEAL, 1, 1),
            new BathPotions("potion.jump", MobEffects.JUMP, 3600, 0),
            new BathPotions("potion.jump.strong", MobEffects.JUMP, 1800, 1),
            new BathPotions("potion.speed", MobEffects.MOVEMENT_SPEED, 3600, 0),
            new BathPotions("potion.speed.strong", MobEffects.MOVEMENT_SPEED, 1800, 1),
            new BathPotions("potion.speed.long", MobEffects.MOVEMENT_SPEED, 9600, 0),
            new BathPotions("potion.strength", MobEffects.DAMAGE_BOOST, 3600, 0),
            new BathPotions("potion.strength.strong", MobEffects.DAMAGE_BOOST, 1800, 1),
            new BathPotions("potion.strength.long", MobEffects.DAMAGE_BOOST, 9600, 0),
            new BathPotions("potion.regen", MobEffects.REGENERATION, 900, 0),
            new BathPotions("potion.regen.strong", MobEffects.REGENERATION, 450, 1),
            new BathPotions("potion.regen.long", MobEffects.REGENERATION, 2400, 0),
            new BathPotions("potion.poison", MobEffects.POISON, 900, 0),
            new BathPotions("potion.poison.strong", MobEffects.POISON, 450, 1),
            new BathPotions("potion.poison.long", MobEffects.POISON, 2400, 0),
            new BathPotions("potion.fireresistance", MobEffects.FIRE_RESISTANCE, 3600, 0),
            new BathPotions("potion.fireresistance.long", MobEffects.FIRE_RESISTANCE, 9600, 0),
            new BathPotions("potion.nightvision", MobEffects.NIGHT_VISION, 3600, 0),
            new BathPotions("potion.nightvision.long", MobEffects.NIGHT_VISION, 9600, 0),
            new BathPotions("potion.weakness", MobEffects.WEAKNESS, 1800, 0),
            new BathPotions("potion.weakness.long", MobEffects.WEAKNESS, 4800, 0),
            new BathPotions("potion.slowness", MobEffects.MOVEMENT_SLOWDOWN, 1800, 0),
            new BathPotions("potion.slowness.long", MobEffects.MOVEMENT_SLOWDOWN, 4800, 0),
            new BathPotions("potion.waterbreathing", MobEffects.WATER_BREATHING, 3600, 0),
            new BathPotions("potion.waterbreathing.long", MobEffects.WATER_BREATHING, 9600, 0),
            new BathPotions("potion.invisibility", MobEffects.INVISIBILITY, 3600, 0),
            new BathPotions("potion.invisibility.long", MobEffects.INVISIBILITY, 9600, 0));

    static Optional<BathPotions> of(FluidStack fluid) {
        return ALL.stream().filter(potion -> fluid.is(GTFluids.get(potion.fluid))).findFirst();
    }

    /** Food takes only one potion. */
    static boolean isIn(ItemStack food) {
        return food.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(KEY);
    }

    /** Returns a single piece with this in it. */
    ItemStack addTo(ItemStack food) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", effect.getRegisteredName());
        tag.putInt("time", ticks);
        tag.putInt("lvl", amplifier);
        tag.putInt("chance", CHANCE);
        ItemStack spiked = food.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, spiked, data -> data.put(KEY, tag));
        return spiked;
    }

    @SubscribeEvent
    static void onEaten(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || !isIn(event.getItem())) return;
        CompoundTag tag = event.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getCompound(KEY);
        if (player.getRandom().nextInt(CERTAIN) >= tag.getInt("chance")) return;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        if (id == null) return;
        BuiltInRegistries.MOB_EFFECT.getHolder(id).ifPresent(found ->
                player.addEffect(new MobEffectInstance(found, tag.getInt("time"), tag.getInt("lvl"))));
    }
}
