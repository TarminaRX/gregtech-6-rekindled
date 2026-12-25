package gregtech.recipe;

import gregtech.block.RockType;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** What a laser engraver cuts out of foil, gem plates and stone. Each pattern needs a lens of a certain colour, which stays. */
final class LaserEngraving implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long ENERGY_PER_TICK_FOR_CRYSTALS = 256;
    private static final long DURATION = 64;
    private static final int FOILS = 4;

    /** Foils and the number of the wiring that is cut out of them. Those of copper are a group. */
    private static final Map<String, Integer> WIRING = Map.of("Gold", 30003, "Platinum", 30005, "Thaumium", 30011, "Manasteel", 30011,
            "Mithril", 30011, "Netherite", 30011, "Enderium", 30013, "Signalum", 30015);
    private static final int COPPER_WIRING = 30001;
    private static final int DIAMOND_CIRCUIT = 30401;
    private static final int RUBY_CIRCUIT = 30402;
    private static final int EMERALD_CIRCUIT = 30403;
    private static final int SAPPHIRE_CIRCUIT = 30404;
    /** The original's groups "any emerald" and "any sapphire", which nothing else needs. It takes rubies out of the second. */
    private static final List<String> EMERALDS =
            List.of("Emerald", "Aquamarine", "Morganite", "Emeradic", "Heliodor", "Goshenite", "Bixbite", "Maxixe");
    private static final List<String> SAPPHIRES =
            List.of("Sapphire", "GreenSapphire", "OrangeSapphire", "YellowSapphire", "BlueSapphire", "PurpleSapphire");

    /**
     * What becomes of smooth stone. The port does not have these shapes yet, so none of this works until
     * {@link OldItems} knows them.
     *
     * @param shape damage value of the result in the original
     */
    record StonePattern(LaserLens lens, int shape, long duration) {}

    static final int SMOOTH = 7;
    static final List<StonePattern> STONE_PATTERNS = List.of(
            new StonePattern(LaserLens.WHITE, 6, DURATION), // Chiseled.
            new StonePattern(LaserLens.CYAN, 3, 16), // Bricks.
            new StonePattern(LaserLens.RED, 10, 16), // Tiles.
            new StonePattern(LaserLens.GREEN, 11, 16), // Small tiles.
            new StonePattern(LaserLens.MAGENTA, 12, 16), // Small bricks.
            new StonePattern(LaserLens.BLUE, 13, 16), // Windmill tiles.
            new StonePattern(LaserLens.YELLOW, 14, 16), // The other windmill tiles.
            new StonePattern(LaserLens.PINK, 15, 16)); // Square bricks.

    /** @param input with as many pieces as it takes */
    private record Pattern(ItemStack input, ItemStack output, long energyPerTick, long duration) {}

    private record Patterns(Map<Item, LaserLens> lenses, Map<LaserLens, Map<Item, Pattern>> byLens) {}

    private volatile Patterns patterns;

    @Override
    public void prepare() {
        patterns();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        Patterns known = patterns();
        for (ItemStack lens : inputs) {
            LaserLens color = known.lenses.get(lens.getItem());
            if (color == null) continue;
            for (ItemStack input : inputs) {
                Pattern pattern = known.byLens.get(color).get(input.getItem());
                if (pattern == null || input.getCount() < pattern.input.getCount()) continue;
                return Optional.of(new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(pattern.input.getCount())), RecipeInput.kept(lens)),
                        List.of(RecipeOutput.certain(pattern.output)), List.of(), List.of(), pattern.energyPerTick, pattern.duration));
            }
        }
        return Optional.empty();
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        Patterns known = patterns();
        return known.byLens.entrySet().stream().flatMap(byLens -> byLens.getKey().items()
                .flatMap(lens -> byLens.getValue().values().stream().map(pattern -> new MachineRecipe(
                        List.of(RecipeInput.used(pattern.input), RecipeInput.kept(new ItemStack(lens))),
                        List.of(RecipeOutput.certain(pattern.output)), List.of(), List.of(), pattern.energyPerTick, pattern.duration))));
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return patterns().lenses.containsKey(input.getItem())
                || patterns().byLens.values().stream().anyMatch(byInput -> byInput.containsKey(input.getItem()));
    }

    /** Items have to be registered first. */
    private Patterns patterns() {
        Patterns result = patterns;
        if (result == null) patterns = result = create();
        return result;
    }

    private static Patterns create() {
        Map<Item, LaserLens> lenses = new HashMap<>();
        Map<LaserLens, Map<Item, Pattern>> byLens = new EnumMap<>(LaserLens.class);
        for (LaserLens color : LaserLens.values()) {
            color.items().forEach(lens -> lenses.put(lens, color));
            byLens.put(color, new HashMap<>());
        }
        Patterns patterns = new Patterns(lenses, byLens);

        MaterialGroup.COPPER.members().forEach(copper -> addWiring(patterns, copper.name(), COPPER_WIRING));
        WIRING.forEach((material, wiring) -> addWiring(patterns, material, wiring));
        MaterialGroup.DIAMOND.members().forEach(diamond -> addCrystal(patterns, diamond.name(), DIAMOND_CIRCUIT));
        EMERALDS.forEach(emerald -> addCrystal(patterns, emerald, EMERALD_CIRCUIT));
        SAPPHIRES.forEach(sapphire -> addCrystal(patterns, sapphire, SAPPHIRE_CIRCUIT));
        addCrystal(patterns, "Ruby", RUBY_CIRCUIT);

        OldItems.find("minecraft:stone", OldItems.ANY_META).forEach(stone -> add(patterns, LaserLens.WHITE,
                new ItemStack(stone), new ItemStack(Items.CHISELED_STONE_BRICKS), ENERGY_PER_TICK, DURATION));
        for (RockType rock : GTRocks.rocks().keySet()) {
            for (StonePattern pattern : STONE_PATTERNS) {
                for (Item smooth : OldItems.find(rock.originalId(), SMOOTH)) {
                    OldItems.find(rock.originalId(), pattern.shape).forEach(result -> add(patterns, pattern.lens,
                            new ItemStack(smooth), new ItemStack(result), ENERGY_PER_TICK, pattern.duration));
                }
            }
        }
        return patterns;
    }

    private static void addWiring(Patterns patterns, String material, int wiring) {
        add(patterns, LaserLens.RED, stack("foil", material, FOILS), GTTechnology.get(wiring).toStack(), ENERGY_PER_TICK, DURATION);
    }

    private static void addCrystal(Patterns patterns, String gem, int circuit) {
        add(patterns, LaserLens.GREEN, stack("plateGem", gem, 1), GTTechnology.get(circuit).toStack(), ENERGY_PER_TICK_FOR_CRYSTALS, DURATION);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    private static void add(Patterns patterns, LaserLens lens, ItemStack input, ItemStack output, long energyPerTick, long duration) {
        if (input.isEmpty()) return; // Not every material has every form.
        Pattern other = patterns.byLens.get(lens).put(input.getItem(), new Pattern(input, output, energyPerTick, duration));
        if (other != null) throw new IllegalStateException("Two patterns for " + input + " and a lens in " + lens);
    }
}
