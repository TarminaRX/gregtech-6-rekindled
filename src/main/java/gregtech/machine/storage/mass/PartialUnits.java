package gregtech.machine.storage.mass;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialUnits;
import gregtech.registry.DustPiles;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * How mass storage of one form takes others of the same material, such as nuggets for ingots. What is not enough for a
 * whole item yet is kept as an amount of material.
 */
final class PartialUnits {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final String RAW_ORE = "oreRaw";
    private static final String RAW_BLOCK = "blockRaw";
    private static final int PIECES_PER_BLOCK = 9;
    private static final int MAXIMUM_COUNT = 64;

    /** Forms that can become each other. */
    private enum Family { DUST, INGOT, WIRE, GEM, PLATE, GEM_PLATE, CRUSHED, PURIFIED, CENTRIFUGED, RAW }

    private PartialUnits() {}

    /** How much material a piece adds to a storage, or 0 if it only takes its own kind. */
    static long added(ItemStack kind, ItemStack piece) {
        Optional<Content> stored = MaterialItemLookup.contentOf(kind);
        Optional<Content> offered = MaterialItemLookup.contentOf(piece);
        if (stored.isEmpty() || offered.isEmpty() || stored.get().material() != offered.get().material() || isGlass(kind, stored.get())) return 0;
        Family family = familyOf(stored.get().form());
        return family != null && family == familyOf(offered.get().form()) ? amountOf(offered.get().form()) : 0;
    }

    /** How much material one of the stored items is, or 0 if that does not matter. */
    static long perItem(ItemStack kind) {
        return MaterialItemLookup.contentOf(kind).map(content -> amountOf(content.form())).orElse(0L);
    }

    /** The one stack that fits an amount best. As in the original, the rest is gone. */
    static ItemStack stackOf(ItemStack kind, long amount) {
        Optional<Content> content = MaterialItemLookup.contentOf(kind);
        if (amount <= 0 || content.isEmpty()) return ItemStack.EMPTY;
        Material material = content.get().material();
        Family family = familyOf(content.get().form());
        return switch (family) {
            case null -> ItemStack.EMPTY;
            case DUST -> DustPiles.of(material, amount);
            case INGOT -> ingots(material, amount);
            case WIRE -> stack("wireGt01", material, amount, amountOf(MaterialCatalog.get().form("wireGt01")));
            case GEM -> stack("gem", material, amount, UNIT);
            case PLATE -> stack("plate", material, amount, UNIT);
            case GEM_PLATE -> stack("plateGem", material, amount, UNIT);
            case CRUSHED -> stack("crushedTiny", material, amount, amountOf(MaterialCatalog.get().form("crushedTiny")));
            case PURIFIED -> stack("crushedPurifiedTiny", material, amount, amountOf(MaterialCatalog.get().form("crushedPurifiedTiny")));
            case CENTRIFUGED -> stack("crushedCentrifugedTiny", material, amount, amountOf(MaterialCatalog.get().form("crushedCentrifugedTiny")));
            case RAW -> stack(RAW_ORE, material, amount, UNIT);
        };
    }

    private static ItemStack ingots(Material material, long amount) {
        if (amount < UNIT / PIECES_PER_BLOCK) return ItemStack.EMPTY;
        ItemStack stack = ItemStack.EMPTY;
        if (amount >= UNIT * 72) stack = stack("blockIngot", material, amount, UNIT * PIECES_PER_BLOCK);
        if (stack.isEmpty() && amount >= UNIT && (amount >= UNIT * 16 || amount % UNIT == 0)) stack = stack("ingot", material, amount, UNIT);
        if (stack.isEmpty() && amount >= UNIT / 4 && (amount >= UNIT * 8 || amount % (UNIT / 4) <= amount % (UNIT / 9))) {
            stack = stack("chunkGt", material, amount, UNIT / 4);
        }
        return stack.isEmpty() ? stack("nugget", material, amount, UNIT / 9) : stack;
    }

    private static ItemStack stack(String form, Material material, long amount, long perItem) {
        long count = amount / perItem;
        return count <= 0 ? ItemStack.EMPTY : MaterialItemLookup.stack(form, material, (int) Math.min(count, MAXIMUM_COUNT));
    }

    /** Glass and glass panes of vanilla do not become each other. */
    private static boolean isGlass(ItemStack kind, Content content) {
        return content.material().name().equals("Glass")
                && BuiltInRegistries.ITEM.getKey(kind.getItem()).getNamespace().equals("minecraft");
    }

    /** The original has no amount for raw ore, because it depends on who asks. */
    private static long amountOf(MaterialForm form) {
        return switch (form.name()) {
            case RAW_ORE -> UNIT;
            case RAW_BLOCK -> UNIT * PIECES_PER_BLOCK;
            default -> form.amount();
        };
    }

    private static @Nullable Family familyOf(MaterialForm form) {
        if (form.hasTag("PREFIX.DUST_BASED")) return Family.DUST;
        if (form.hasTag("PREFIX.INGOT_BASED")) return Family.INGOT;
        if (form.hasTag("PREFIX.WIRE_BASED")) return Family.WIRE;
        return switch (form.name()) {
            case "gem", "blockGem" -> Family.GEM;
            case "plate", "blockPlate" -> Family.PLATE;
            case "plateGem", "blockPlateGem" -> Family.GEM_PLATE;
            case "crushed", "crushedTiny" -> Family.CRUSHED;
            case "crushedPurified", "crushedPurifiedTiny" -> Family.PURIFIED;
            case "crushedCentrifuged", "crushedCentrifugedTiny" -> Family.CENTRIFUGED;
            case RAW_ORE, RAW_BLOCK -> Family.RAW;
            default -> null;
        };
    }
}
