package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.item.UsbData;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Takes a thing apart and writes down on a USB stick what it was made of. */
public final class MolecularScannerRecipes {
    /** The key in the content of {@link UsbData#MATERIAL}. The value is the name of a material. */
    static final String MATERIAL = "material";
    /** Both scanners and replicators work with USB 3.0. */
    static final int USB_TIER = 3;

    private static final int FIRST_USABLE_STICK = 32000 + USB_TIER;
    private static final int BEST_STICK = 32004;
    private static final String SCANNABLE_FORM = "PREFIX.SCANNABLE";
    private static final long ENERGY_PER_TICK = 512;
    private static final long DURATION_PER_PARTICLE = 512;

    static final String ORIGINAL_PLANKS = "gregtech:gt.block.planks";
    static final Map<Integer, String> PLANKS = Map.of(7, "Rainbowood", 9, "Wood", 10, "WoodTreated");
    private static final Supplier<Map<Item, Material>> PLANK_ITEMS = Suppliers.memoize(MolecularScannerRecipes::planks);

    public static final RecipeMap MOLECULAR_SCANNER = RecipeMap.of("gt.recipe.scannermolecular", List.of(new Scanning()));

    private MolecularScannerRecipes() {}

    /** Whether it is a USB stick that is good enough. Hard drives and cables are something else. */
    static boolean isStick(ItemStack stack) {
        for (int number = FIRST_USABLE_STICK; number <= BEST_STICK; number++) if (stack.is(GTTechnology.get(number).get())) return true;
        return false;
    }

    static UsbData dataOf(Material material) {
        CompoundTag content = new CompoundTag();
        content.putString(MATERIAL, material.name());
        return new UsbData(USB_TIER, UsbData.MATERIAL, content);
    }

    /** The material that ends up on the stick, or empty if the thing cannot be scanned. */
    static Optional<Material> scan(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        Optional<Material> material = MaterialItemLookup.contentOf(stack)
                .filter(content -> content.form().hasTag(SCANNABLE_FORM)).map(MaterialItemLookup.Content::material);
        // The one with the number 0 stands for nothing, such as in an empty tube.
        return material.or(() -> Optional.ofNullable(PLANK_ITEMS.get().get(stack.getItem())))
                .or(() -> stack.is(Tags.Items.GLASS_BLOCKS_CHEAP) ? Optional.of(MaterialCatalog.get().material("Glass")) : Optional.empty())
                .filter(found -> found.id() > 0);
    }

    /** What counts as a plate of wood in the original, by its damage value there. Fireproof ones are the same, except those of plain wood. */
    private static Map<Item, Material> planks() {
        Map<Item, Material> planks = new HashMap<>();
        PLANKS.forEach((number, material) -> List.of("", ".fireproof").forEach(kind -> {
            if (!kind.isEmpty() && material.equals("Wood")) return;
            OldItems.find(ORIGINAL_PLANKS + kind, number).forEach(item -> planks.put(item, MaterialCatalog.get().material(material)));
        }));
        return Map.copyOf(planks);
    }

    private static final class Scanning implements RecipeSource {
        @Override
        public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
            ItemStack stick = ItemStack.EMPTY;
            ItemStack scanned = ItemStack.EMPTY;
            for (ItemStack input : inputs) {
                if (stick.isEmpty() && isStick(input)) stick = input;
                else if (scanned.isEmpty()) scanned = input;
            }
            if (stick.isEmpty()) return Optional.empty();
            ItemStack empty = stick.copyWithCount(1);
            ItemStack thing = scanned.copyWithCount(1);
            return scan(scanned).map(material -> new MachineRecipe(List.of(thing, empty), List.of(dataOf(material).writeTo(empty)),
                    ENERGY_PER_TICK, (material.protons() + material.neutrons()) * DURATION_PER_PARTICLE));
        }

        @Override
        public boolean accepts(Level level, ItemStack input) {
            return isStick(input) || scan(input).isPresent();
        }
    }
}
