package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Presses the dust of gems back together with explosives. A selector tag says how large the gem gets.
 *
 * <p>The original has a loop for each kind of gem. Any diamond becomes an industrial one, and any emerald or sapphire an
 * ordinary one. Explosives that the port does not have yet are left out until {@link OldItems} knows them.
 */
public final class ImplosionRecipes {
    private static final long DURATION = 256;
    private static final int LARGEST_STACK = 64;

    /** @param count how many it takes for a single dust */
    private record Explosive(String oldItem, int meta, int count) {}

    private static final List<Explosive> EXPLOSIVES = List.of(
            new Explosive("minecraft:tnt", OldItems.ANY_META, 8),
            new Explosive(OldItems.MACHINES, 32104, 12), // Boomstick.
            new Explosive(OldItems.MACHINES, 32713, 2), // Dynamite.
            new Explosive(OldItems.MACHINES, 32712, 1)); // Strong dynamite.

    /** What a selector tag stands for. @param explosives times as many as for a single dust */
    private record Size(String form, int dusts, int explosives) {}

    private static final List<Size> SIZES = List.of(new Size("plateGem", 1, 1), new Size("gem", 1, 1),
            new Size("gemFlawless", 2, 4), new Size("gemExquisite", 4, 8));

    private static final List<String> EMERALDS =
            List.of("Emerald", "Aquamarine", "Morganite", "Emeradic", "Heliodor", "Goshenite", "Bixbite", "Maxixe");
    private static final List<String> SAPPHIRES =
            List.of("Ruby", "Sapphire", "GreenSapphire", "OrangeSapphire", "YellowSapphire", "BlueSapphire", "PurpleSapphire");
    /** These become what they were before. */
    private static final List<String> OTHERS = List.of(
            "Amethyst", "AmethystEnder",
            "Almandine", "Andradite", "Grossular", "Pyrope", "Spessartine", "Uvarovite",
            "OceanJasper", "RainforestJasper", "RedJasper", "BlueJasper", "GreenJasper", "YellowJasper",
            "TigerEye", "CatsEye", "DragonEye", "HawksEye", "BlackEye", "TigerIron",
            "BrownAventurine", "YellowAventurine", "GreenAventurine", "BlackAventurine", "BlueAventurine", "RedAventurine",
            "Spinel", "BalasRuby", "Topaz", "BlueTopaz", "Tanzanite", "Zanite", "Amazonite", "Alexandrite", "Opal", "OnyxRed",
            "OnyxBlack", "Peridot", "Craponite", "Dioptase");

    public static final RecipeMap IMPLOSION = RecipeMap.of("gt.recipe.implosioncompressor", List.of(new LazyRecipes(ImplosionRecipes::create)));

    private ImplosionRecipes() {}

    private static List<MachineRecipe> create() {
        Map<String, String> gems = new HashMap<>();
        MaterialGroup.DIAMOND.members().forEach(diamond -> gems.put(diamond.name(), "DiamondIndustrial"));
        EMERALDS.forEach(emerald -> gems.put(emerald, "Emerald"));
        SAPPHIRES.forEach(sapphire -> gems.put(sapphire, "Sapphire"));
        OTHERS.forEach(gem -> gems.put(gem, gem));

        List<MachineRecipe> recipes = new ArrayList<>();
        for (Explosive explosive : EXPLOSIVES) {
            for (Item item : OldItems.find(explosive.oldItem, explosive.meta)) {
                gems.forEach((from, to) -> addSizes(recipes, new ItemStack(item, explosive.count), from, to));
            }
        }
        return recipes;
    }

    private static void addSizes(List<MachineRecipe> recipes, ItemStack explosive, String from, String to) {
        for (int number = 0; number < SIZES.size(); number++) {
            Size size = SIZES.get(number);
            ItemStack dust = stack("dust", from, size.dusts);
            ItemStack gem = stack(size.form, to, 1);
            if (dust.isEmpty() || gem.isEmpty()) throw new IllegalStateException("No " + size.form + " can be made of " + from);
            recipes.add(new MachineRecipe(
                    List.of(RecipeInput.used(dust),
                            RecipeInput.used(explosive.copyWithCount(Math.min(LARGEST_STACK, explosive.getCount() * size.explosives))),
                            RecipeInput.kept(GTSelectorTags.all().get(number).toStack())),
                    List.of(RecipeOutput.certain(gem)), List.of(), List.of(), 0, DURATION));
        }
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
