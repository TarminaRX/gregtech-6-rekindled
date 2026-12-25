package gregtech.tool;

import gregtech.config.GTConfig;
import gregtech.registry.GTDataComponents;
import gregtech.tool.ToolProperties.Effect;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Durability of tools, in the units of {@link ToolProperties}.
 *
 * <p>This does not use vanilla durability, which would bring repairing, mending and unbreaking along. The original has
 * none of them. Its numbers also get too large for vanilla.
 *
 * <p>A tool without materials, as shown in the creative tab, breaks on the first use that can break it and never wears.
 */
public final class ToolWear {
    private static final int EFFECT_LEVEL = 2;
    private static final int WEAKNESS_TICKS = 300;
    private static final int MINING_FATIGUE_TICKS = 1200;

    private ToolWear() {}

    public static long maximum(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (materials == null) return 1;
        // The original goes through a float here, which shows in the durability of Infinity tools.
        float multiplier = tool.getItem() instanceof MaterialToolItem item ? item.properties().durabilityMultiplier() : 1;
        return Math.max(1, (long) (materials.head().toolDurability() * 100 * multiplier));
    }

    public static long current(ItemStack tool) {
        return tool.getOrDefault(GTDataComponents.TOOL_WEAR, 0L);
    }

    /** Wears a tool that may only break later, because the action it is used for is not over yet. */
    static void add(ItemStack tool, long amount, LivingEntity user) {
        if (amount <= 0 || user.hasInfiniteMaterials() || !tool.has(GTDataComponents.TOOL_MATERIALS)) return;
        pay(tool, amount);
    }

    /** Wears a tool and breaks it if that was too much. An amount of 0 only checks. */
    public static void addAndBreak(ItemStack tool, long amount, LivingEntity user) {
        if (user.hasInfiniteMaterials()) return;
        boolean breaks = !tool.has(GTDataComponents.TOOL_MATERIALS) ? amount >= maximum(tool) : pay(tool, amount);
        if (breaks) breakTool(tool, user);
    }

    /** @return whether that was too much for the tool */
    private static boolean pay(ItemStack tool, long amount) {
        long wear = tool.getItem() instanceof MaterialToolItem item ? item.pay(tool, amount) : amount;
        if (wear > 0) tool.set(GTDataComponents.TOOL_WEAR, current(tool) + wear);
        return current(tool) >= maximum(tool);
    }

    /** What is left of a tool after using it in a crafting grid: the worn tool, or scrap if it broke. */
    static ItemStack afterCrafting(ItemStack tool, long amount) {
        ItemStack worn = tool.copyWithCount(1);
        return pay(worn, amount) ? scrapOf(tool, RandomSource.create()) : worn;
    }

    private static void breakTool(ItemStack tool, LivingEntity user) {
        SoundEvent sound = breakingSound(tool);
        if (sound != SoundEvents.EMPTY) user.level().playSound(null, user.blockPosition(), sound, SoundSource.PLAYERS, 1, 1);
        ItemStack scrap = scrapOf(tool, user.getRandom());
        boolean isHarmless = tool.getItem() instanceof MaterialToolItem item && item.properties().has(Effect.BREAKS_HARMLESSLY);
        tool.shrink(1);
        if (user instanceof Player player) {
            if (!player.getInventory().add(scrap)) player.drop(scrap, false);
        } else {
            user.spawnAtLocation(scrap);
        }
        if (isHarmless || !GTConfig.Server.TOOL_BREAK_FATIGUE.get()) return;
        // "If you work so hard that your Tool breaks, you should probably take a break yourself."
        user.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS, EFFECT_LEVEL));
        user.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, MINING_FATIGUE_TICKS, EFFECT_LEVEL));
    }

    /** A tool without materials makes the sound of crafting, as in the original. */
    private static SoundEvent breakingSound(ItemStack tool) {
        if (!(tool.getItem() instanceof MaterialToolItem item)) return SoundEvents.ITEM_BREAK;
        ToolProperties.Sounds sounds = item.properties().sounds();
        return (tool.has(GTDataComponents.TOOL_MATERIALS) ? sounds.breaking() : sounds.crafting()).get();
    }

    private static ItemStack scrapOf(ItemStack tool, RandomSource random) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (materials == null || !(tool.getItem() instanceof MaterialToolItem item)) return ItemStack.EMPTY;
        return item.remains(materials, random);
    }
}
