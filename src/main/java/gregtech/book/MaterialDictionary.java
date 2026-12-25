package gregtech.book;

import com.google.common.base.Suppliers;
import gregtech.material.Composition;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Writes the dictionary of a material when somebody opens it, from the material's data, as the original's
 * {@code UT.Books.createMaterialDictionary} does. Nothing of it is stored.
 */
final class MaterialDictionary {
    static final String AUTHOR = "Material Dictionary Foundation";
    private static final String LINE = "===================\n";
    private static final int ENTRIES_PER_PAGE = 6;
    private static final String DECOMPOSABLE = "COMPOUNDS.DECOMPOSABLE";
    private static final String ELEMENT = "ATOMIC.ELEMENT";
    private static final Set<String> NOT_LISTED_AS_ATOMIC = Set.of(ELEMENT, "ATOMIC.NONMETAL");
    private static final List<String> ENCHANTMENT_KINDS = List.of("Tool", "Weapon", "Ammo", "Ranged", "Fishing", "Armor");

    /** Materials by name, with those that only the original's map of all materials had. */
    private static final Supplier<Map<String, Material>> MATERIALS = Suppliers.memoize(() ->
            MaterialCatalog.get().materials().stream().collect(Collectors.toMap(Material::name, material -> material)));

    /** The steps in the order of the pages about what to process for getting a material. */
    private record Source(ProcessingStep step, String verb) {}

    private static final List<Source> SOURCES = List.of(new Source(ProcessingStep.SMELTING, "smelt"),
            new Source(ProcessingStep.SOLIDIFYING, "smelt and solidify"), new Source(ProcessingStep.BURNING, "burn"),
            new Source(ProcessingStep.PULVERIZING, "pulverise"), new Source(ProcessingStep.BENDING, "bend"),
            new Source(ProcessingStep.COMPRESSING, "compress"), new Source(ProcessingStep.CRUSHING, "crush"),
            new Source(ProcessingStep.CUTTING, "cut"), new Source(ProcessingStep.FORGING, "forge"),
            new Source(ProcessingStep.SMASHING, "smash"), new Source(ProcessingStep.WORKING, "use in other ways"));

    private MaterialDictionary() {}

    static WrittenText write(BookLibrary.Dictionary data) {
        Material material = MATERIALS.get().get(data.material());
        if (material == null) throw new IllegalStateException("No material " + data.material() + " for its dictionary");
        return new WrittenText(material.displayName(), AUTHOR, new Writer(material, data, BookLibrary.get()).pages());
    }

    private static final class Writer {
        private final Material material;
        private final BookLibrary.Dictionary data;
        private final BookLibrary library;
        private final List<String> pages = new ArrayList<>();

        Writer(Material material, BookLibrary.Dictionary data, BookLibrary library) {
            this.material = material;
            this.data = data;
            this.library = library;
        }

        List<String> pages() {
            pages.add(LINE + material.displayName() + "\n" + LINE + "ID: " + (material.id() < 0 ? "NONE" : material.id())
                    + "\nMelting: " + material.meltingPoint() + " K\nBoiling: " + material.boilingPoint() + " K\nPlasma: " + material.plasmaPoint()
                    + " K\n" + LINE + "Density:\n" + (material.density() == 0 ? "???" : material.density()) + " g/cm3\n"
                    + material.weightOf(MaterialUnits.UNIT) + " kg/unit\n" + LINE);
            structure();
            tools();
            tagged("Properties", "properties");
            tagged("Machine Processing", "machines");
            listed("Materials which can be decomposed to this", inOrder().stream().filter(other -> other.components() != null
                    && other.hasTag(DECOMPOSABLE) && other.components().parts().stream().anyMatch(part -> part.material().equals(material.name()))).toList());
            tagged("Ore Processing", "ores");
            if (!material.byproducts().isEmpty()) {
                pages.add(material.byproducts().stream().map(name -> nameOf(name) + "\n").collect(Collectors.joining("", "Ore Byproducts\n" + LINE, "")));
            }
            listed("Ores with this as Byproduct", inOrder().stream().filter(other -> other.byproducts().contains(material.name())).toList());
            pages.add("Processing Data\n" + LINE + target("Smelting", ProcessingStep.SMELTING) + target("Solidifying", ProcessingStep.SOLIDIFYING)
                    + target("Burning", ProcessingStep.BURNING) + target("Pulverising", ProcessingStep.PULVERIZING) + target("Crushing", ProcessingStep.CRUSHING));
            pages.add("Processing Data\n" + LINE + target("Bending", ProcessingStep.BENDING) + target("Compressing", ProcessingStep.COMPRESSING)
                    + target("Cutting", ProcessingStep.CUTTING) + target("Forging", ProcessingStep.FORGING) + target("Smashing", ProcessingStep.SMASHING));
            pages.add("Processing Data\n" + LINE + target("Working", ProcessingStep.WORKING));
            pages.add("Thaumaturgic Data\n" + LINE + "Aspects:\n" + (data.aspects().isEmpty() ? "None\n" : data.aspects().stream().map(aspect -> aspect + "\n")
                    .collect(Collectors.joining())) + LINE);
            SOURCES.forEach(this::sources);
            for (Composition recipe : material.alloyRecipes()) pages.add(alloy(material, recipe));
            for (String name : data.alloyReferences()) {
                Material alloy = MATERIALS.get().get(name);
                if (alloy == null) continue;
                for (Composition recipe : alloy.alloyRecipes()) {
                    if (recipe.parts().stream().anyMatch(part -> part.material().equals(material.name()))) pages.add(alloy(alloy, recipe));
                }
            }
            int number = 0;
            for (String description : data.descriptions()) {
                if (description != null && !description.isEmpty()) pages.add("Description Pg " + ++number + "\n" + LINE + description);
            }
            return pages.stream().map(BookLibrary::withLineBreaks).toList();
        }

        private void structure() {
            if (material.components() == null) {
                if (!material.hasTag(ELEMENT)) return;
                StringBuilder page = new StringBuilder("Atomic Structure:\nProtons: " + material.protons() + "\nElectrons: " + material.electrons()
                        + "\nNeutrons: " + material.neutrons() + "\nMass: " + material.mass() + "\n" + LINE);
                for (BookLibrary.Tag tag : tags("atomic")) {
                    if (!NOT_LISTED_AS_ATOMIC.contains(tag.name()) && material.hasTag(tag.name())) page.append(tag.longName()).append('\n');
                }
                pages.add(page.toString());
                return;
            }
            pages.add(components("Components per " + material.components().divider() + "\n" + LINE, material.components()));
        }

        private void tools() {
            if (material.toolTypes() > 0) {
                pages.add("Tool Properties\n" + LINE + "Durability:\n" + material.toolDurability() + "\nQuality:\n" + material.toolQuality()
                        + "\nSpeed:\n" + material.toolSpeed() + "\nHandle:\n" + nameOf(material.handleMaterial()) + "\n" + LINE);
            }
            List<List<String>> enchantments = data.enchantments().all();
            for (int kind = 0; kind < ENCHANTMENT_KINDS.size(); kind++) {
                List<String> names = enchantments.get(kind);
                if (names.isEmpty()) continue;
                pages.add(names.stream().map(name -> name + "\n").collect(Collectors.joining("", ENCHANTMENT_KINDS.get(kind) + " Enchantments\n" + LINE, LINE)));
            }
        }

        private void tagged(String heading, String group) {
            List<String> found = tags(group).stream().filter(tag -> material.hasTag(tag.name())).map(tag -> tag.longName() + "\n").toList();
            if (!found.isEmpty()) pages.add(heading + "\n" + LINE + String.join("", found));
        }

        private List<BookLibrary.Tag> tags(String group) {
            return library.tags().stream().filter(tag -> tag.group().equals(group)).toList();
        }

        /** Six to a page. */
        private void listed(String heading, List<Material> materials) {
            for (int first = 0; first < materials.size(); first += ENTRIES_PER_PAGE) {
                pages.add(materials.subList(first, Math.min(materials.size(), first + ENTRIES_PER_PAGE)).stream().map(other -> other.displayName() + "\n")
                        .collect(Collectors.joining("", heading + "\n" + LINE, "")));
            }
        }

        private String target(String step, ProcessingStep kind) {
            MaterialAmount target = material.resultOf(kind);
            String what = target.amount() <= 0 ? "nothing" : target.material().equals(material.name()) ? "itself" : nameOf(target.material());
            return step + ":\n" + units(target.amount()) + " " + what + "\n";
        }

        /** Every material that becomes this one in a step, most of it first. */
        private void sources(Source source) {
            Map<Candidate, Long> found = new HashMap<>();
            for (Candidate other : targeting(source.step)) {
                MaterialAmount target = other.target(source.step);
                if (!other.name.equals(material.name()) && target.material().equals(material.name()) && target.amount() > 0) {
                    found.put(other, target.amount());
                }
            }
            List<Map.Entry<Candidate, Long>> sorted = new ArrayList<>(found.entrySet());
            sorted.sort(Map.Entry.<Candidate, Long>comparingByValue().reversed());
            String heading = "Resources to " + source.verb + " for getting " + material.displayName() + "\n" + LINE;
            for (int first = 0; first < sorted.size(); first += ENTRIES_PER_PAGE) {
                pages.add(sorted.subList(first, Math.min(sorted.size(), first + ENTRIES_PER_PAGE)).stream()
                        .map(entry -> units(entry.getValue()) + " from 1 " + entry.getKey().displayName + "\n")
                        .collect(Collectors.joining("", heading, "")));
            }
        }

        /**
         * The original keeps these in a hash set, and the order of a hash set decides between equal amounts. Where that
         * matters, the order is known. Elsewhere it is built from the numbers that order it there.
         */
        private Collection<Candidate> targeting(ProcessingStep step) {
            Optional<List<String>> known = library.sourceOrder(material.name(), step);
            if (known.isPresent()) {
                Map<String, BookLibrary.Order> orders = library.materialOrder().stream()
                        .collect(Collectors.toMap(BookLibrary.Order::name, order -> order, (first, second) -> first));
                return known.get().stream().map(name -> Candidate.of(orders.get(name), library)).toList();
            }
            List<Candidate> members = new ArrayList<>();
            for (BookLibrary.Order order : library.materialOrder()) {
                Candidate other = Candidate.of(order, library);
                if (other != null && (other.name.equals(material.name()) || other.target(step).material().equals(material.name()))) members.add(other);
            }
            members.sort(Comparator.comparingInt(Candidate::hash));
            return new HashSet<>(members);
        }

        private List<Material> inOrder() {
            return library.materialOrder().stream().map(order -> MATERIALS.get().get(order.name())).filter(other -> other != null).toList();
        }
    }

    /** A material that may become another one, with the number that orders it in the original's hash sets. */
    private record Candidate(String name, String displayName, int hash, Function<ProcessingStep, MaterialAmount> targets) {
        static Candidate of(BookLibrary.Order order, BookLibrary library) {
            Material material = MATERIALS.get().get(order.name());
            if (material != null) return new Candidate(material.name(), material.displayName(), order.hash(), material::resultOf);
            BookLibrary.OtherSource other = library.otherSources().get(order.name());
            if (other == null) return null;
            return new Candidate(other.name(), other.displayName(), order.hash(), step -> other.targets().getOrDefault(step, new MaterialAmount(other.name(), 0)));
        }

        MaterialAmount target(ProcessingStep step) {
            return targets.apply(step);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Candidate candidate && candidate.name.equals(name);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private static String alloy(Material alloy, Composition recipe) {
        return components("Alloy:\n" + alloy.displayName() + "\n" + LINE + "Melting: " + alloy.meltingPoint() + " K\nBoiling: " + alloy.boilingPoint()
                + " K\n" + LINE + "Components per " + recipe.divider() + "\n", recipe);
    }

    private static String components(String heading, Composition composition) {
        return composition.parts().stream().map(part -> part.amount() / MaterialUnits.UNIT + " " + nameOf(part.material()) + "\n")
                .collect(Collectors.joining("", heading, ""));
    }

    private static String nameOf(String name) {
        Material found = MATERIALS.get().get(name);
        return found == null ? name : found.displayName();
    }

    /** Whole units, a point and thousandths, cut and not padded: 1.0, 0.500, 0.50. */
    private static String units(long amount) {
        return amount / MaterialUnits.UNIT + "." + (int) (((double) (amount % MaterialUnits.UNIT) / (double) MaterialUnits.UNIT) * 1000);
    }
}
