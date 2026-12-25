package gregtech.material;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a material gives the things made of it, as {@code mEnchantmentTools} and its siblings in the original. The lists
 * come from {@code reference/enchantments.json}.
 *
 * <p>The package must not use the game, so {@link #apply} names its classes in full instead of importing them.
 */
public final class MaterialEnchantments {
    /** What a thing is used as. A tool can be several, see {@code gregtech.tool.ToolEnchantments}. */
    public enum Use {TOOL, WEAPON, AMMO, RANGED, FISHING, ARMOR}

    /**
     * One enchantment of a list.
     *
     * @param id    of the enchantment today, such as {@code minecraft:sharpness}
     * @param level as in the original, which may be higher than an enchanting table gives
     */
    public record Leveled(String id, int level) {}

    /** The names of 1.7.10, and what they are today. Four of them are this mod's own. */
    private static final Map<String, String> IDS = Map.ofEntries(
            Map.entry("enchantment.protect.all", "minecraft:protection"), Map.entry("enchantment.protect.fire", "minecraft:fire_protection"),
            Map.entry("enchantment.protect.fall", "minecraft:feather_falling"), Map.entry("enchantment.protect.explosion", "minecraft:blast_protection"),
            Map.entry("enchantment.protect.projectile", "minecraft:projectile_protection"), Map.entry("enchantment.oxygen", "minecraft:respiration"),
            Map.entry("enchantment.waterWorker", "minecraft:aqua_affinity"), Map.entry("enchantment.thorns", "minecraft:thorns"),
            Map.entry("enchantment.damage.all", "minecraft:sharpness"), Map.entry("enchantment.damage.undead", "minecraft:smite"),
            Map.entry("enchantment.damage.arthropods", "minecraft:bane_of_arthropods"), Map.entry("enchantment.knockback", "minecraft:knockback"),
            Map.entry("enchantment.fire", "minecraft:fire_aspect"), Map.entry("enchantment.lootBonus", "minecraft:looting"),
            Map.entry("enchantment.digging", "minecraft:efficiency"), Map.entry("enchantment.untouching", "minecraft:silk_touch"),
            Map.entry("enchantment.durability", "minecraft:unbreaking"), Map.entry("enchantment.lootBonusDigger", "minecraft:fortune"),
            Map.entry("enchantment.arrowDamage", "minecraft:power"), Map.entry("enchantment.arrowKnockback", "minecraft:punch"),
            Map.entry("enchantment.arrowFire", "minecraft:flame"), Map.entry("enchantment.arrowInfinite", "minecraft:infinity"),
            Map.entry("enchantment.lootBonusFishing", "minecraft:luck_of_the_sea"), Map.entry("enchantment.fishingSpeed", "minecraft:lure"),
            Map.entry("enchantment.damage.werewolf", "gregtech:werebane"), Map.entry("enchantment.damage.endermen", "gregtech:disjunction"),
            Map.entry("enchantment.damage.slime", "gregtech:dissolving"), Map.entry("enchantment.damage.radioactivity", "gregtech:radioactivity"));

    private static final String FILE = "enchantments.json";
    private static Map<String, Map<Use, List<Leveled>>> byMaterial;

    private MaterialEnchantments() {}

    /** In the original's order. A list may name an enchantment twice; the last one counts. */
    public static List<Leveled> of(Material material, Use use) {
        return all().getOrDefault(material.name(), Map.of()).getOrDefault(use, List.of());
    }

    /** The id of today for a name of 1.7.10, such as {@code enchantment.damage.all}. */
    public static String idOf(String originalName) {
        String id = IDS.get(originalName);
        if (id == null) throw new IllegalArgumentException("Unknown enchantment of the original: " + originalName);
        return id;
    }

    /**
     * Enchants something made of the material for its use, as the original does when it is made. Levels of what the stack
     * already has are replaced.
     */
    public static void apply(net.minecraft.world.item.ItemStack stack, Material material, Use use, net.minecraft.core.HolderLookup.Provider registries) {
        List<Leveled> enchantments = of(material, use);
        if (enchantments.isEmpty()) return;
        var lookup = registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(stack, mutable -> {
            for (Leveled enchantment : enchantments) {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,
                        net.minecraft.resources.ResourceLocation.parse(enchantment.id()));
                lookup.get(key).ifPresent(holder -> mutable.set(holder, enchantment.level()));
            }
        });
    }

    private static synchronized Map<String, Map<Use, List<Leveled>>> all() {
        if (byMaterial == null) byMaterial = load();
        return byMaterial;
    }

    private static Map<String, Map<Use, List<Leveled>>> load() {
        Map<String, Map<Use, List<Leveled>>> materials = new HashMap<>();
        ReferenceDataLoader.readEach(FILE, "materials", Exported.class, exported -> {
            Map<Use, List<Leveled>> uses = new EnumMap<>(Use.class);
            put(uses, Use.TOOL, exported.tools);
            put(uses, Use.WEAPON, exported.weapons);
            put(uses, Use.AMMO, exported.ammo);
            put(uses, Use.RANGED, exported.ranged);
            put(uses, Use.FISHING, exported.fishing);
            put(uses, Use.ARMOR, exported.armor);
            materials.put(exported.material, uses);
        });
        return materials;
    }

    private static void put(Map<Use, List<Leveled>> uses, Use use, List<ExportedLevel> list) {
        if (list == null || list.isEmpty()) return;
        List<Leveled> converted = new ArrayList<>();
        for (ExportedLevel entry : list) converted.add(new Leveled(idOf(entry.enchantment), entry.level));
        uses.put(use, List.copyOf(converted));
    }

    /** One line of the file, as Gson fills it. */
    private static final class Exported {
        String material;
        List<ExportedLevel> tools, weapons, ammo, ranged, fishing, armor;
    }

    private static final class ExportedLevel {
        String enchantment;
        int level;
    }
}
