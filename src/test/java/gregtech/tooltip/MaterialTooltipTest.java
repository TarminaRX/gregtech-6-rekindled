package gregtech.tooltip;

import gregtech.GregTech;
import gregtech.block.MachineCasing;
import gregtech.block.OreBlockType;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.StorageBlockType;
import gregtech.material.BeaconPayment;
import gregtech.material.FurnaceFuel;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialForm;
import gregtech.recipe.Growth;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.tooltip.OriginalTooltips.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares the tooltips of all material items, ores, storage blocks and casings line by line with what the original
 * showed, with F3+H on.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class MaterialTooltipTest {
    private static final Pattern OWN_ENCHANTMENT = Pattern.compile("enchantment\\.damage\\.\\w+");
    private static final int SHOWN_DIFFERENCES = 30;

    /** What covers say comes from elsewhere. */
    static boolean ownLine(String line) {
        return !line.equals("§8This Item can be used as Cover")
                && !line.equals("Use Chisel to change Design");
    }

    /** The export has the keys of the original's own enchantments, because names only reach clients. */
    static String withPortNames(String line) {
        return OWN_ENCHANTMENT.matcher(line).replaceAll(found ->
                ResourceLocation.parse(MaterialEnchantments.idOf(found.group())).toLanguageKey("enchantment"));
    }

    @Test
    void itemsSayWhatTheOriginalSaid(MinecraftServer server) {
        Comparison comparison = new Comparison();
        MaterialCatalog catalog = MaterialCatalog.get();
        for (Tooltip original : OriginalTooltips.all()) {
            if (!original.kind().equals("item")) continue;
            Material material = material(original.material());
            MaterialForm form = catalog.form(original.prefix());
            if (material == null || GTMaterialItems.find(form, material).isEmpty()) {
                comparison.missing(original.prefix());
                continue;
            }
            comparison.compare(original, subject(form, material, null));
        }
        comparison.check(56_425);
    }

    @Test
    void blocksSayWhatTheOriginalSaid(MinecraftServer server) {
        Map<String, Function<Material, BlockFacts>> blocks = blocks();
        Comparison comparison = new Comparison();
        MaterialCatalog catalog = MaterialCatalog.get();
        for (Tooltip original : OriginalTooltips.all()) {
            if (!original.kind().equals("block")) continue;
            Material material = material(original.material());
            Function<Material, BlockFacts> facts = blocks.get(original.name());
            BlockFacts block = material == null || facts == null ? null : facts.apply(material);
            if (block == null) {
                comparison.missing(original.name());
                continue;
            }
            MaterialForm form = catalog.form(original.prefix());
            // Only items pay beacons in the original.
            comparison.compare(original, new MaterialTooltip.Subject(form, material, true, block, FurnaceFuel.burnTime(form, material), false));
        }
        comparison.check(56_933);
    }

    @Test
    void burnAndPayAsInTheOriginal(MinecraftServer server) {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<String> wrong = new ArrayList<>();
        int compared = 0;
        for (Tooltip original : OriginalTooltips.all()) {
            if (original.kind().equals("fluid")) continue;
            Material material = material(original.material());
            if (material == null) continue;
            MaterialForm form = catalog.form(original.prefix());
            compared++;
            int burnTime = FurnaceFuel.burnTime(form, material);
            if (burnTime != original.fuel()) wrong.add(original.prefix() + " " + material.name() + " burns " + burnTime + " instead of " + original.fuel());
            if (original.kind().equals("item") && BeaconPayment.accepts(form, material) != original.beacon()) {
                wrong.add(original.prefix() + " " + material.name() + " pays a beacon: " + !original.beacon());
            }
        }
        assertEquals(List.of(), wrong.stream().limit(SHOWN_DIFFERENCES).toList(), wrong.size() + " differ");
        Growth.atLeast(113_361, compared, "items and blocks that burn and pay like the original's");
    }

    private static MaterialTooltip.Subject subject(MaterialForm form, Material material, BlockFacts block) {
        return new MaterialTooltip.Subject(form, material, true, block, FurnaceFuel.burnTime(form, material), BeaconPayment.accepts(form, material));
    }

    private static Material material(String name) {
        MaterialCatalog catalog = MaterialCatalog.get();
        if (catalog.materials().stream().noneMatch(material -> material.name().equals(name))) return null;
        Material material = catalog.material(name);
        return material.isReplaced() ? null : material;
    }

    /** The original's blocks by registry name, with what this mod's equivalent says about itself, or null if it has none. */
    private static Map<String, Function<Material, BlockFacts>> blocks() {
        Map<String, Function<Material, BlockFacts>> blocks = new HashMap<>();
        for (StorageBlockType type : StorageBlockType.ALL) blocks.put(storageName(type), material -> exists(type.form(), material) ? Subjects.storage(type, material) : null);
        blocks.put("gregtech:gt.meta.storage.solid", material -> exists(StorageBlockType.SOLID.form(), material) ? Subjects.storage(StorageBlockType.SOLID, material) : null);
        for (MachineCasing casing : MachineCasing.ALL) {
            if (casing.isHull()) blocks.put("gregtech:gt.meta.machine" + switch (casing.formName()) {
                case "casingMachine" -> "";
                case "casingMachineDouble" -> ".double";
                case "casingMachineQuadruple" -> ".quadruple";
                default -> ".dense";
            }, material -> exists(casing.form(), material) ? Subjects.casing(casing, material) : null);
        }
        Map<String, String> grounds = new HashMap<>();
        for (Tooltip original : OriginalTooltips.all()) {
            if (original.kind().equals("block") && original.name().startsWith("gregtech:gt.meta.ore.normal.") && !original.prefix().equals("oreVanillastone")) {
                grounds.put(original.prefix(), original.name().substring("gregtech:gt.meta.ore.normal.".length()));
            }
        }
        grounds.put("oreVanillastone", "default");
        for (OreBlockType type : OreBlockTypes.all()) {
            String form = type.kind() == OreKind.SMALL ? OreBlockTypes.get(type.host(), OreKind.NORMAL).formName() : type.formName();
            String ground = grounds.get(form);
            if (ground == null) continue;
            String kind = switch (type.kind()) {
                case NORMAL -> "normal";
                case SMALL -> "small";
                case BROKEN -> "broken";
            };
            Map<Material, ?> ores = GTOreBlocks.all().get(type);
            blocks.put("gregtech:gt.meta.ore." + kind + "." + ground, material -> ores.containsKey(material) ? Subjects.ore(type, material) : null);
        }
        return blocks;
    }

    private static boolean exists(MaterialForm form, Material material) {
        return MaterialItemLookup.find(form, material).isPresent();
    }

    private static String storageName(StorageBlockType type) {
        String form = type.formName();
        String contents = form.replaceFirst("^(block|crateGt64|crateGt)", "");
        String kind = form.startsWith("crateGt64") ? "crate.64." : form.startsWith("crateGt") ? "crate." : "storage.";
        return "gregtech:gt.meta." + kind + Character.toLowerCase(contents.charAt(0)) + contents.substring(1);
    }

    private static final class Comparison {
        private final List<String> differences = new ArrayList<>();
        private final Map<String, Integer> missing = new TreeMap<>();
        private int same;

        void missing(String what) {
            missing.merge(what, 1, Integer::sum);
        }

        void compare(Tooltip original, MaterialTooltip.Subject subject) {
            List<String> expected = original.lines().stream().filter(MaterialTooltipTest::ownLine).map(MaterialTooltipTest::withPortNames).toList();
            List<String> actual = MaterialTooltip.lines(subject, true).stream().map(Component.class::cast).map(Legacy::of).toList();
            if (expected.equals(actual)) {
                same++;
            } else if (withoutPieces(expected).equals(withoutPieces(actual))) {
                // The pieces that a crafting grid would split it into are not in the port yet.
                missing("joining and splitting");
            } else {
                differences.add(original.name() + " " + original.material() + "\n  original: " + expected + "\n  port:     " + actual);
            }
        }

        private static List<String> withoutPieces(List<String> lines) {
            return lines.stream().filter(line -> !line.startsWith("§bHas Shapeless Recipes")).toList();
        }

        void check(int knownSame) {
            GregTech.LOGGER.info("Tooltips: {} same, {} differ, not in the port: {}", same, differences.size(), missing);
            assertEquals(List.of(), differences.stream().limit(SHOWN_DIFFERENCES).toList(), differences.size() + " differ");
            Growth.atLeast(knownSame, same, "tooltips like the original's");
        }
    }
}
