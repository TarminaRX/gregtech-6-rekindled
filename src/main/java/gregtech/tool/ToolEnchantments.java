package gregtech.tool;

import gregtech.material.Material;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The enchantments that a tool has by its material, as {@code MultiItemTool.isItemStackUsable} gives them. They are not
 * stored on the stack but worked out whenever the game asks, so that every tool has them, however it was made.
 */
public final class ToolEnchantments {
    private static final List<Use> ORDER = List.of(Use.TOOL, Use.WEAPON, Use.RANGED);

    private ToolEnchantments() {}

    /**
     * @param uses what the tool counts as
     * @param head the material that decides
     * @param own  what the kind of tool has by itself. If the material gives the same, the tool gets one level more than the better of both
     */
    public static List<Leveled> of(Set<Use> uses, Material head, List<Leveled> own) {
        List<Leveled> collected = new ArrayList<>();
        for (Use use : ORDER) if (uses.contains(use)) collected.addAll(MaterialEnchantments.of(head, use));
        for (Leveled extra : own) {
            if (extra.level() <= 0) continue;
            int index = indexOf(collected, extra.id());
            if (index < 0) collected.add(extra);
            else collected.set(index, new Leveled(extra.id(), 1 + Math.max(collected.get(index).level(), extra.level())));
        }
        // Writing them onto a stack in that order keeps the first place of an enchantment and the last level.
        List<Leveled> result = new ArrayList<>();
        for (Leveled enchantment : collected) {
            int index = indexOf(result, enchantment.id());
            if (index < 0) result.add(enchantment);
            else result.set(index, enchantment);
        }
        return List.copyOf(result);
    }

    /** The Fortune of a tool, which the original also hands to what tools do to drops. */
    static int fortune(Level level, ItemStack tool) {
        return tool.getEnchantmentLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE));
    }

    public static int levelOf(List<Leveled> enchantments, Holder<Enchantment> enchantment) {
        String id = enchantment.getRegisteredName();
        for (Leveled leveled : enchantments) if (leveled.id().equals(id)) return leveled.level();
        return 0;
    }

    /** Those of the material first, then what is stored on the stack, which wins. Unknown ones are left out. */
    public static ItemEnchantments combine(List<Leveled> fromMaterial, ItemEnchantments stored, RegistryLookup<Enchantment> lookup) {
        if (fromMaterial.isEmpty()) return stored;
        ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (Leveled enchantment : fromMaterial) lookup.get(key(enchantment)).ifPresent(holder -> all.set(holder, enchantment.level()));
        for (var entry : stored.entrySet()) all.set(entry.getKey(), entry.getIntValue());
        return all.toImmutable();
    }

    static ResourceKey<Enchantment> key(Leveled enchantment) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(enchantment.id()));
    }

    private static int indexOf(List<Leveled> enchantments, String id) {
        for (int i = 0; i < enchantments.size(); i++) if (enchantments.get(i).id().equals(id)) return i;
        return -1;
    }
}
