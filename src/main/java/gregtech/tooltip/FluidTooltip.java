package gregtech.tooltip;

import com.google.common.base.Suppliers;
import gregtech.fluid.FluidDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialOrigins;
import gregtech.material.MaterialUnits;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** What the original's fluid display, {@code ItemFluidDisplay.addInformation}, says about a fluid, line by line. */
public final class FluidTooltip {
    private static final String KEY = "tooltip.gregtech.fluid.";
    private static final int ZERO_CELSIUS = 273;
    /** What the original shows when something went wrong. */
    private static final String ERROR = "error";
    /** The fuel maps of the original with their names, in its order. */
    private static final List<List<String>> FUEL_MAPS = List.of(List.of("fluidbed", "Fluidized Bed Fuels"), List.of("burn", "Burnable Fuels"),
            List.of("gas", "Gas Fuels"), List.of("hot", "Hot Fuels"), List.of("plasma", "Plasma Fuels"), List.of("engine", "Engine Fuels"),
            List.of("turbine", "Turbine Fuels"), List.of("magic", "Magic Fuels"));
    /** Fluids that the original renames to another one when it finds them. */
    private static final Set<String> RENAMED = Set.of("ethanol", "kerosene", "molten.latex");
    private static final Map<String, String> NAMES = FUEL_MAPS.stream().collect(java.util.stream.Collectors.toMap(List::getFirst, List::getLast));
    /** Fuel per litre, times one unit, by map and fluid. */
    private static final Supplier<Map<String, Map<Fluid, BigInteger>>> FUELS = Suppliers.memoize(FluidTooltip::loadFuels);

    private FluidTooltip() {}

    /**
     * @param amount   0 if the display stands for the fluid as such
     * @param advanced whether F3+H is on, which shows the original's name of the fluid
     */
    public static List<Component> lines(Fluid fluid, FluidDefinition definition, long amount, boolean advanced) {
        List<Component> lines = new ArrayList<>();
        String name = definition.name();
        if (name.equals(ERROR)) return List.of(text("error", "THIS IS AN ERROR AND SHOULD NEVER BE OBTAINABLE!!!").withStyle(ChatFormatting.RED));
        if (advanced) lines.add(Component.literal("Registry: " + name));
        if (RENAMED.contains(name) || definition.is("NONSTANDARD")) lines.add(text("nonstandard", "NON-STANDARD FLUID!").withStyle(ChatFormatting.RED));
        if (amount > 0) lines.add(Component.translatableWithFallback(KEY + "amount", "Amount: %s L", number(amount)).withStyle(ChatFormatting.BLUE));
        Optional<MaterialOrigins.FluidWorth> worth = MaterialOrigins.worthOf(name);
        Material material = worth.flatMap(part -> MaterialCatalog.get().find(part.material())).orElse(null);
        if (material != null) {
            if (amount > 0 && worth.get().litresPerUnit() > 0) {
                long units = MaterialUnits.convert(amount, worth.get().litresPerUnit(), MaterialUnits.UNIT, MaterialUnits.Rounding.DOWN);
                if (units > 0) {
                    int thousandths = (int) (((units % MaterialUnits.UNIT) / (double) MaterialUnits.UNIT) * 1000);
                    lines.add(Component.translatableWithFallback(KEY + "worth", "Worth: %s Units of %s", units / MaterialUnits.UNIT + "."
                            + (thousandths < 1 ? "000" : thousandths < 10 ? "00" + thousandths : thousandths < 100 ? "0" + thousandths : thousandths),
                            material.displayName()).withStyle(ChatFormatting.BLUE));
                }
            }
            if (material.formula() != null && !material.formula().isEmpty()) lines.add(Component.literal(material.formula()).withStyle(ChatFormatting.YELLOW));
        }
        int temperature = definition.temperature();
        lines.add(Component.translatableWithFallback(KEY + "temperature", "Temperature: %s K (%s°C)", temperature, temperature - ZERO_CELSIUS)
                .withStyle(ChatFormatting.RED));
        state(definition, material, lines);
        int density = definition.density();
        if (density > 0) lines.add(Component.translatableWithFallback(KEY + "density.heavy", "Density: %s ; Heavier than Air (typically moves down)", density).withStyle(ChatFormatting.GREEN));
        else if (density < 0) lines.add(Component.translatableWithFallback(KEY + "density.light", "Density: %s ; Lighter than Air (typically moves up)", density).withStyle(ChatFormatting.GREEN));
        else lines.add(text("density.air", "Density: 0 ; As dense as Air (typically still moves down)").withStyle(ChatFormatting.GREEN));
        if (definition.luminosity() != 0) lines.add(Component.translatableWithFallback(KEY + "luminosity", "Luminosity: %s", definition.luminosity()).withStyle(ChatFormatting.YELLOW));
        if (definition.viscosity() != 0) lines.add(Component.translatableWithFallback(KEY + "viscosity", "Viscosity: %s", definition.viscosity()).withStyle(ChatFormatting.BLUE));
        if (definition.is("COOKING_OIL")) lines.add(text("cooking_oil", "Usable as Cooking Oil in a GT Oven to duplicate Meat and Fish").withStyle(ChatFormatting.DARK_GREEN));
        if (definition.is("SIMPLE")) lines.add(text("simple", "This is a simple Fluid that is easy to handle").withStyle(ChatFormatting.DARK_GREEN));
        if (definition.is("POWER_CONDUCTING")) {
            lines.add(text("power_conducting", "This is a Power Conducting Fluid").withStyle(ChatFormatting.DARK_GREEN));
            lines.add(text("no_tanks", "Cannot be stored in any normal GT6 Storage Tanks!").withStyle(ChatFormatting.GOLD));
        }
        if (definition.is("ACID")) lines.add(text("acid", "Acidic! Handle with Care!").withStyle(ChatFormatting.GOLD));
        if (definition.is("MAGIC")) lines.add(text("magic", "Magical! Handle with Care!").withStyle(ChatFormatting.GOLD));
        if (definition.is("LUBRICANT")) {
            lines.add(text("industrial", "Industrial Use ONLY!").withStyle(ChatFormatting.GOLD));
            lines.add(text("not_flammable", "Not Flammable!").withStyle(ChatFormatting.RED));
        } else {
            fuels(fluid, amount, lines);
        }
        lines.add((definition.ownedByGregTech() ? text("owner.gregtech", "Fluid owned by GT6") : text("owner.vanilla", "Fluid owned by vanilla Minecraft"))
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    /** As the original, which tells where other mods would disagree with it about gas and liquid. */
    private static void state(FluidDefinition definition, Material material, List<Component> lines) {
        Line state = Line.of(ChatFormatting.GREEN, text("state_label", "State: "));
        if (definition.is("PLASMA")) {
            state.then(ChatFormatting.YELLOW, text("state.plasma", "Plasma"));
            if (definition.gaseous()) state.then(ChatFormatting.GOLD, text("plasma.gas", " (Note: Considered a Gas by Mods other than GT!)"));
            else state.then(ChatFormatting.RED, text("liquid.warning", " (Warning: Considered a Liquid by Mods other than GT!)"));
            lines.add(state.done());
        } else if (!definition.is("LIQUID") && (definition.gaseous() || definition.is("GAS"))) {
            state.then(ChatFormatting.AQUA, text("state.gas", "Gas"));
            if (!definition.gaseous()) state.then(ChatFormatting.RED, text("liquid.warning", " (Warning: Considered a Liquid by Mods other than GT!)"));
            lines.add(state.done());
        } else {
            state.then(ChatFormatting.BLUE, text("state.liquid", "Liquid"));
            if (material != null && MaterialItemLookup.find(MaterialCatalog.get().form("ingot"), material).isPresent()) {
                state.then(ChatFormatting.AQUA, text("castable", " (Might able to cast into Molds)"));
            }
            lines.add(state.done());
            if (definition.gaseous()) lines.add(text("gas.warning", " (Warning: Considered a Gas by Mods other than GT!)").withStyle(ChatFormatting.RED));
        }
    }

    private static void fuels(Fluid fluid, long amount, List<Component> lines) {
        BigInteger unit = BigInteger.valueOf(MaterialUnits.UNIT);
        FUELS.get().forEach((map, fuels) -> {
            BigInteger value = fuels.get(fluid);
            if (value == null || value.signum() <= 0) return;
            Line line = Line.of(ChatFormatting.RED, Component.translatableWithFallback(KEY + "fuel." + map, NAMES.get(map))).then(ChatFormatting.RED, ": ")
                    .then(ChatFormatting.WHITE, number(value.divide(unit).longValueExact()));
            if (amount > 1) {
                line.then(ChatFormatting.YELLOW, " GU/L; ").then(ChatFormatting.WHITE, number(value.multiply(BigInteger.valueOf(amount)).divide(unit).longValueExact()))
                        .then(ChatFormatting.YELLOW, " GU total");
            } else {
                line.then(ChatFormatting.YELLOW, " GU/L ");
            }
            lines.add(line.done());
        });
    }

    /** The best fuel value of each fluid in each map: energy times one unit, per litre. */
    private static Map<String, Map<Fluid, BigInteger>> loadFuels() {
        Map<String, Map<Fluid, BigInteger>> maps = new LinkedHashMap<>();
        BigInteger unit = BigInteger.valueOf(MaterialUnits.UNIT);
        for (List<String> map : FUEL_MAPS) {
            Map<Fluid, BigInteger> fuels = new HashMap<>();
            for (MachineRecipe recipe : ExportedRecipes.of("gt.recipe.fuels." + map.getFirst()).recipes()) {
                if (recipe.fluidInputs().isEmpty()) continue;
                FluidStack input = recipe.fluidInputs().getFirst();
                BigInteger value = BigInteger.valueOf(Math.abs(recipe.energyPerTick())).multiply(BigInteger.valueOf(recipe.duration()))
                        .multiply(unit).divide(BigInteger.valueOf(input.getAmount()));
                fuels.merge(input.getFluid(), value, BigInteger::max);
            }
            maps.put(map.getFirst(), Map.copyOf(fuels));
        }
        return maps;
    }

    /** Numbers as the original writes them: with an underscore between thousands, from 10,000 on. */
    static String number(long number) {
        if (number > -10_000 && number < 10_000) return Long.toString(number);
        String digits = Long.toString(Math.abs(number));
        StringBuilder text = new StringBuilder(number < 0 ? "-" : "");
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) text.append('_');
            text.append(digits.charAt(i));
        }
        return text.toString();
    }

    private static MutableComponent text(String key, String english) {
        return Component.translatableWithFallback(KEY + key, english);
    }
}
