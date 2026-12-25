package gregtech.loot;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gregtech.block.misc.CoinData;
import gregtech.block.misc.CoinPicture;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Turns the items of the original's loot into those of today. What does not exist yet is left out. */
public final class OldStacks {
    private static final String MATERIAL_ITEMS = "gregtech:gt.meta.";
    private static final String COIN_SHAPE = "gt.coin.shape.";
    private static final int SPLASH = 16384;
    private static final int KIND = 15;
    private static final int ROW_BITS = 0xFFFF;

    /** Vanilla's enchantments by their numbers in 1.7.10. The original's own four do not exist any more. */
    private static final Map<Integer, ResourceKey<Enchantment>> ENCHANTMENTS = Map.ofEntries(
            Map.entry(0, Enchantments.PROTECTION), Map.entry(1, Enchantments.FIRE_PROTECTION), Map.entry(2, Enchantments.FEATHER_FALLING),
            Map.entry(3, Enchantments.BLAST_PROTECTION), Map.entry(4, Enchantments.PROJECTILE_PROTECTION), Map.entry(5, Enchantments.RESPIRATION),
            Map.entry(6, Enchantments.AQUA_AFFINITY), Map.entry(7, Enchantments.THORNS), Map.entry(16, Enchantments.SHARPNESS),
            Map.entry(17, Enchantments.SMITE), Map.entry(18, Enchantments.BANE_OF_ARTHROPODS), Map.entry(19, Enchantments.KNOCKBACK),
            Map.entry(20, Enchantments.FIRE_ASPECT), Map.entry(21, Enchantments.LOOTING), Map.entry(32, Enchantments.EFFICIENCY),
            Map.entry(33, Enchantments.SILK_TOUCH), Map.entry(34, Enchantments.UNBREAKING), Map.entry(35, Enchantments.FORTUNE),
            Map.entry(48, Enchantments.POWER), Map.entry(49, Enchantments.PUNCH), Map.entry(50, Enchantments.FLAME),
            Map.entry(51, Enchantments.INFINITY), Map.entry(61, Enchantments.LUCK_OF_THE_SEA), Map.entry(62, Enchantments.LURE));

    /**
     * What an item of the original has become.
     *
     * @param components        what it carries, such as the picture on a coin
     * @param enchantments      what it is enchanted with, which needs the registries of a world
     * @param randomEnchantment whether it becomes an enchanted book of a random kind
     */
    public record Found(Item item, DataComponentPatch components, Map<ResourceKey<Enchantment>, Integer> enchantments, boolean randomEnchantment) {
        static Found plain(Item item) {
            return new Found(item, DataComponentPatch.EMPTY, Map.of(), false);
        }
    }

    private OldStacks() {}

    public static Optional<Found> find(OldChests.Entry entry) {
        OldChests.OldStack old = entry.item();
        if (entry.randomized() && old.item().equals("minecraft:enchanted_book")) return Optional.of(new Found(Items.BOOK, DataComponentPatch.EMPTY, Map.of(), true));
        CompoundTag tag = parse(old.nbt());
        if (tag.contains(COIN_SHAPE + "0.0")) return coin(tag);
        if (old.item().equals("minecraft:potion")) return Optional.of(potion(old.meta()));
        Optional<Item> item = old.item().startsWith(MATERIAL_ITEMS) && old.prefix() != null && old.material() != null
                ? materialItem(old.prefix(), old.material())
                : OldItems.find(old.item(), old.meta()).stream().findFirst();
        return item.map(found -> new Found(found, customData(tag), enchantments(tag), false));
    }

    private static Optional<Item> materialItem(String prefix, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        if (catalog.forms().stream().noneMatch(form -> form.name().equals(prefix))) return Optional.empty();
        if (catalog.materials().stream().noneMatch(candidate -> candidate.name().equals(material))) return Optional.empty();
        return MaterialItemLookup.find(catalog.form(prefix), catalog.material(material));
    }

    /** The coins of old chests have a picture on them. */
    private static Optional<Found> coin(CompoundTag tag) {
        String material = tag.getString("gt.material");
        if (MaterialCatalog.get().materials().stream().noneMatch(candidate -> candidate.name().equals(material))) return Optional.empty();
        CoinPicture picture = new CoinPicture(tag.getBoolean("gt.coin.unique"), rows(tag, 0), rows(tag, 1));
        ItemStack coins = GTMiscBlocks.coins(new CoinData(material, picture), 1);
        return coins.isEmpty() ? Optional.empty() : Optional.of(new Found(coins.getItem(), coins.getComponentsPatch(), Map.of(), false));
    }

    private static List<Integer> rows(CompoundTag tag, int layer) {
        List<Integer> rows = new ArrayList<>();
        for (int row = 0; row < CoinPicture.SIZE; row++) rows.add(tag.getShort(COIN_SHAPE + layer + "." + row) & ROW_BITS);
        return rows;
    }

    /** By the damage values of 1.7.10, which only these use. */
    private static Found potion(int meta) {
        ItemStack potion = PotionContents.createItemStack((meta & SPLASH) == 0 ? Items.POTION : Items.SPLASH_POTION, kind(meta & KIND));
        return new Found(potion.getItem(), potion.getComponentsPatch(), Map.of(), false);
    }

    private static Holder<Potion> kind(int kind) {
        return switch (kind) {
            case 1 -> Potions.REGENERATION;
            case 2 -> Potions.SWIFTNESS;
            case 3 -> Potions.FIRE_RESISTANCE;
            case 4 -> Potions.POISON;
            case 5 -> Potions.HEALING;
            case 6 -> Potions.NIGHT_VISION;
            case 8 -> Potions.WEAKNESS;
            case 9 -> Potions.STRENGTH;
            case 10 -> Potions.SLOWNESS;
            case 12 -> Potions.HARMING;
            case 13 -> Potions.WATER_BREATHING;
            case 14 -> Potions.INVISIBILITY;
            default -> Potions.WATER;
        };
    }

    /** Books keep which one they are, such as {@code book:"Manual_Steam"}, until somebody reads that. */
    private static DataComponentPatch customData(CompoundTag tag) {
        if (!tag.contains("book")) return DataComponentPatch.EMPTY;
        return DataComponentPatch.builder().set(DataComponents.CUSTOM_DATA, CustomData.of(tag)).build();
    }

    private static Map<ResourceKey<Enchantment>, Integer> enchantments(CompoundTag tag) {
        Map<ResourceKey<Enchantment>, Integer> found = new LinkedHashMap<>();
        ListTag list = tag.getList("ench", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ResourceKey<Enchantment> enchantment = ENCHANTMENTS.get((int) list.getCompound(i).getShort("id"));
            if (enchantment != null) found.put(enchantment, (int) list.getCompound(i).getShort("lvl"));
        }
        return found;
    }

    private static CompoundTag parse(@Nullable String nbt) {
        if (nbt == null) return new CompoundTag();
        try {
            return TagParser.parseTag(nbt);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Cannot read the NBT of loot: " + nbt, e);
        }
    }
}
