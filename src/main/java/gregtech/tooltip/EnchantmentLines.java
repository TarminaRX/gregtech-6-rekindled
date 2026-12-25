package gregtech.tooltip;

import gregtech.material.Material;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.material.MaterialForm;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Which enchantments things made of a material get, one line for each use. */
final class EnchantmentLines {
    private static final String SHOWS_ENCHANTMENTS = "PREFIX.TOOLTIP_ENCHANTS";
    /** Nobody wears tools or weapons, so these forms say nothing about armour. */
    private static final List<String> NEVER_ARMOUR = List.of("PREFIX.TOOL_HEAD", "PREFIX.WEAPON_ALIKE", "PREFIX.AMMO_ALIKE", "PREFIX.TOOL_ALIKE");
    private static final String FIRE_ASPECT = "minecraft:fire_aspect";
    private static final int AUTOSMELTING_LEVEL = 3;

    private EnchantmentLines() {}

    static void addTo(List<Component> lines, MaterialForm form, Material material) {
        if (!form.hasTag(SHOWS_ENCHANTMENTS)) return;
        add(lines, material, Use.TOOL, "Tool: ");
        add(lines, material, Use.WEAPON, "Weapon: ");
        add(lines, material, Use.AMMO, "Ammo: ");
        add(lines, material, Use.RANGED, "Ranged: ");
        add(lines, material, Use.FISHING, "Fishing: ");
        if (NEVER_ARMOUR.stream().noneMatch(form::hasTag)) add(lines, material, Use.ARMOR, "Armor: ");
    }

    private static void add(List<Component> lines, Material material, Use use, String english) {
        List<Leveled> enchantments = MaterialEnchantments.of(material, use);
        if (enchantments.isEmpty()) return;
        Line line = Line.of(ChatFormatting.DARK_PURPLE, MaterialTooltip.text("enchantments." + use.name().toLowerCase(Locale.ROOT), english));
        String separator = "";
        for (Leveled enchantment : enchantments) {
            line.then(ChatFormatting.LIGHT_PURPLE, separator).then(ChatFormatting.LIGHT_PURPLE, name(enchantment));
            if (use == Use.TOOL && enchantment.id().equals(FIRE_ASPECT) && enchantment.level() >= AUTOSMELTING_LEVEL) {
                line.then(ChatFormatting.LIGHT_PURPLE, MaterialTooltip.text("enchantments.autosmelt", " (Autosmelt)"));
            }
            separator = ", ";
        }
        lines.add(line.done());
    }

    private static MutableComponent name(Leveled enchantment) {
        return Component.translatable(ResourceLocation.parse(enchantment.id()).toLanguageKey("enchantment"))
                .append(" ").append(Component.translatable("enchantment.level." + enchantment.level()));
    }
}
