package gregtech.tooltip;

import gregtech.config.GTConfig;
import gregtech.item.CauldronWashing;
import gregtech.material.FurnaceFuel;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialOrigins;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The lines that the original's tooltip handler, {@code GT_API_Proxy_Client.onItemTooltip}, adds to anything made of a
 * material, in its order. Worked out each time a tooltip is shown, since there are tens of thousands of such items.
 *
 * <p>What covers say comes from {@code gregtech.cover}.
 */
public final class MaterialTooltip {
    static final String KEY = "tooltip.gregtech.material.";
    private static final String NEEDS_SHARPENING = "PREFIX.NEEDS_SHARPENING";
    private static final String NEEDS_HANDLE = "PREFIX.NEEDS_HANDLE";
    private static final String SHOWS_MATERIAL = "PREFIX.TOOLTIP_MATERIAL";
    private static final String DONT_SHOW = "PROPERTIES.DONT_SHOW_THIS_COMPONENT";
    /** Materials with ids below this one are elements, as the original numbers them. */
    private static final int FIRST_COMPOUND = 8000;

    /**
     * What the tooltip is about.
     *
     * @param ownItem  whether the item is this mod's own, and not one of vanilla that stands for the material
     * @param block    for blocks, what they add themselves before the rest
     * @param burnTime in ticks, as a furnace sees it
     */
    public record Subject(MaterialForm form, Material material, boolean ownItem, @Nullable BlockFacts block, int burnTime, boolean beaconPayment) {}

    private MaterialTooltip() {}

    /** @param advanced whether F3+H is on, which shows what the item contains */
    public static List<Component> lines(Subject subject, boolean advanced) {
        List<Component> lines = new ArrayList<>();
        MaterialForm form = subject.form();
        Material material = subject.material();
        BlockFacts block = subject.block();
        if (block != null) block.addTo(lines);
        if (block != null && block.crowbar()) lines.add(text("crowbar", "Use Crowbar to open this by harvesting").withStyle(ChatFormatting.DARK_GRAY));
        if (subject.beaconPayment()) lines.add(text("beacon_payment", "Can be used as a Beacon Payment").withStyle(ChatFormatting.DARK_GRAY));
        if (subject.burnTime() > 0) lines.add(Line.of(ChatFormatting.RED, text("fuel", "Fuel Value: "))
                .then(ChatFormatting.WHITE, subject.burnTime() + " (" + (long) subject.burnTime() * FurnaceFuel.HEAT_PER_TICK + " ")
                .then(ChatFormatting.RED, "HU").then(ChatFormatting.WHITE, ")").done());
        prefixListeners(form, material, lines);

        List<MaterialAmount> weights = weights(form, material);
        MaterialCatalog catalog = MaterialCatalog.get();
        boolean unburnable = weights.stream().anyMatch(part -> catalog.material(part.material()).hasTag(MaterialTags.UNBURNABLE));
        if (material.toolTypes() > 0) lines.add(Component.literal("Q: " + material.toolQuality() + " - S: " + material.toolSpeed()
                + " - D: " + material.toolDurability()).withStyle(ChatFormatting.BLUE));
        if (GTConfig.Client.CHEMICAL_FORMULAS.get() && material.formula() != null && !material.formula().isEmpty() && form.hasTag(SHOWS_MATERIAL)) {
            lines.add(Component.literal(material.formula()).withStyle(ChatFormatting.YELLOW));
        }
        if (form.hasTag(NEEDS_SHARPENING)) lines.add(text("needs_sharpening", "Needs to be sharpened before use").withStyle(ChatFormatting.AQUA));
        if (form.hasTag(NEEDS_HANDLE)) lines.add(Line.of(ChatFormatting.AQUA, text("needs_handle", "Requires Handle made of: "))
                .then(ChatFormatting.WHITE, catalog.material(material.handleMaterial()).displayName()).done());
        List<String> sourceOf = MaterialOrigins.of(material).sourceOf();
        if (!sourceOf.isEmpty() && (form.hasTag(MaterialTags.ORE_FORM) || form.hasTag(MaterialTags.DIRTY_ORE_FORM))) {
            lines.add(Line.of(ChatFormatting.AQUA, text("source_of", "Source of: ")).then(ChatFormatting.WHITE,
                    sourceOf.stream().map(name -> catalog.material(name).displayName()).collect(Collectors.joining(", "))).done());
        }
        List<Integer> amounts = PieceAmounts.of(form, material);
        if (!amounts.isEmpty()) lines.add(Line.of(ChatFormatting.AQUA, text("shapeless", "Has Shapeless Recipes with Amounts: "))
                .then(ChatFormatting.WHITE, amounts.toString()).done());
        EnchantmentLines.addTo(lines, form, material);
        if (material.hasTag(MaterialTags.FLAMMABLE)) {
            lines.add(material.hasTag(MaterialTags.EXPLOSIVE) ? text("flammable_explosive", "Flammable and Explosive!").withStyle(ChatFormatting.RED)
                    : text("flammable", "Flammable!").withStyle(ChatFormatting.RED));
        } else if (material.hasTag(MaterialTags.EXPLOSIVE)) {
            lines.add(text("explosive", "Explosive!").withStyle(ChatFormatting.RED));
        }
        if (unburnable && subject.ownItem()) lines.add(text("unburnable", "Unburnable!").withStyle(ChatFormatting.GREEN));

        if (advanced) {
            contents(weights, lines);
        } else {
            lines.add(text("enable_advanced", "Enable F3+H Mode for Info about contained Materials.").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (subject.ownItem()) lines.add(origin(material).withStyle(ChatFormatting.BLUE));
        return lines;
    }

    /** What the original's listeners of a few forms add: washing in a cauldron, and what a rock points to. */
    private static void prefixListeners(MaterialForm form, Material material, List<Component> lines) {
        if (CauldronWashing.washes(form)) lines.add(text("washing", "Throw into Cauldron to clean this Item"));
        if (form.name().equals("rockGt") && !RockIndicators.indicatesNothing(material)) {
            lines.add(Line.of(null, text("rocks", "Indicates occurence of "))
                    .then(material.hasTag(MaterialTags.STONE) ? ChatFormatting.WHITE : ChatFormatting.YELLOW, material.displayName()).done());
        }
    }

    /** The material in the form's weight, then what the form always contains besides, as {@code getAllMaterialWeights}. */
    static List<MaterialAmount> weights(MaterialForm form, Material material) {
        List<MaterialAmount> weights = new ArrayList<>();
        weights.add(new MaterialAmount(material.name(), form.weight()));
        weights.addAll(form.byproducts());
        return weights;
    }

    private static void contents(List<MaterialAmount> weights, List<Component> lines) {
        MaterialCatalog catalog = MaterialCatalog.get();
        boolean first = true;
        for (MaterialAmount part : weights) {
            Material material = catalog.material(part.material());
            if (part.amount() == 0 || material.hasTag(DONT_SHOW)) continue;
            if (first) {
                lines.add(text("contained", "Contained Materials:").withStyle(ChatFormatting.DARK_AQUA));
                first = false;
            }
            double weight = material.weightOf(part.amount());
            long thousandths = ((long) (weight * 1000)) % 1000;
            lines.add(Line.of(ChatFormatting.WHITE, units(part.amount()) + " ")
                    .then(ChatFormatting.YELLOW, material.displayName())
                    .then(ChatFormatting.WHITE, " (")
                    .then(ChatFormatting.AQUA, "M: ").then(ChatFormatting.WHITE, String.valueOf(material.meltingPoint())).then(ChatFormatting.RED, "K ")
                    .then(ChatFormatting.AQUA, " B: ").then(ChatFormatting.WHITE, String.valueOf(material.boilingPoint())).then(ChatFormatting.RED, "K ")
                    .then(ChatFormatting.AQUA, " W: ").then(ChatFormatting.WHITE, (long) weight + "." + threeDigits(thousandths))
                    .then(ChatFormatting.YELLOW, "kg").then(ChatFormatting.WHITE, ")").done());
        }
    }

    /** Units with three decimals, cut off rather than rounded, as {@code UT.Code.displayUnits}. */
    static String units(long amount) {
        if (amount < 0) return "?.???";
        long thousandths = ((amount % MaterialUnits.UNIT) * 1000) / MaterialUnits.UNIT;
        return amount / MaterialUnits.UNIT + "." + threeDigits(thousandths);
    }

    private static String threeDigits(long number) {
        return number < 1 ? "000" : number < 10 ? "00" + number : number < 100 ? "0" + number : String.valueOf(number);
    }

    private static MutableComponent origin(Material material) {
        MaterialOrigins.Origin origin = MaterialOrigins.of(material);
        if (origin.modId() == null) return text("origin.unknown", "Material from an Unknown Mod");
        if (origin.modId().equals(MaterialOrigins.MINECRAFT)) return text("origin.vanilla", "Vanilla Material");
        if (origin.modId().equals(MaterialOrigins.GREG_API)) {
            return material.id() > 0 && material.id() < FIRST_COMPOUND ? text("origin.element", "Material from the Periodic Table of Elements")
                    : text("origin.greg_api", "Random Material handled by Greg API");
        }
        return Component.translatableWithFallback(KEY + "origin.mod", "Material from %s", origin.modName());
    }

    static MutableComponent text(String key, String english) {
        return Component.translatableWithFallback(KEY + key, english);
    }
}
