package gregtech.recipe;

import gregtech.block.plant.FlowerType;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTPlants;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** What machines make of the flowers above ores and of glowtus, see {@code BlockFlowersA}, {@code BlockFlowersB} and {@code BlockGlowtus}. */
public final class IndicatorPlants {
    private static final long DURATION = 16;
    /** Eight flowers or four glowtus rot like a bale of plants. */
    static final int FLOWERS_PER_BALE = 8;
    static final int GLOWTUS_PER_BALE = 4;

    private IndicatorPlants() {}

    static void forEachFlower(Consumer<Item> action) {
        GTPlants.flowers().values().forEach(flower -> action.accept(flower.asItem()));
    }

    static void forEachGlowtus(Consumer<Item> action) {
        GTPlants.glowtus().forEach(glowtus -> action.accept(glowtus.asItem()));
    }

    /** Only some flowers are of any known material: the two kinds of buckwheat, and those with a wooden stem. */
    static void addGrinding(FixedRecipes.Builder recipes) {
        GTPlants.flowers().forEach((type, flower) -> {
            String material = materialOf(type);
            if (material != null) recipes.add(flower.asItem(), stack("dust", material), DURATION);
        });
        forEachGlowtus(glowtus -> recipes.add(glowtus, stack("dustSmall", "Glowstone"), DURATION));
    }

    private static @Nullable String materialOf(FlowerType type) {
        return type.englishName().endsWith("Buckwheat") ? "Wheat" : type.wood();
    }

    /** What is in a glowtus when it melts. */
    public static MaterialAmount glowstoneInGlowtus() {
        return new MaterialAmount("Glowstone", MaterialUnits.UNIT / 4);
    }

    private static ItemStack stack(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }
}
