package gregtech.machine.reactor;

import gregtech.machine.reactor.RodType.FuelNumbers;
import gregtech.machine.reactor.RodType.Kind;
import gregtech.registry.GTReactors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** What the original tells about rods. The numbers of a fuel depend on the coolant, so its tooltip shows one after the other. */
public final class RodTooltips {
    /** Wear of a rod that is not overloaded: 100 for each of the 1200 ticks of a minute. */
    private static final int WEAR_PER_MINUTE = 120_000;
    /** How long each coolant is shown. */
    private static final int MILLISECONDS_PER_COOLANT = 5_000;
    /** In the original's order. Distilled water stands for semiheavy water as well. */
    private static final List<Coolant> COOLANTS = List.of(Coolant.DISTILLED_WATER, Coolant.HEAVY_WATER, Coolant.TRITIATED_WATER, Coolant.TIN, Coolant.SODIUM,
            Coolant.INDUSTRIAL_COOLANT, Coolant.LITHIUM_CHLORIDE, Coolant.THORIUM_SALT, Coolant.CARBON_DIOXIDE, Coolant.HELIUM);

    private RodTooltips() {}

    /** @param milliseconds a clock that decides which coolant is shown */
    public static void add(RodType type, RodState state, long milliseconds, List<Component> lines) {
        lines.add(line("use", ChatFormatting.DARK_GRAY));
        String kind = type.kind().path();
        switch (type.kind()) {
            case EMPTY, ABSORBER, REFLECTOR -> lines.add(line(kind, ChatFormatting.AQUA));
            case DEPLETED -> {
                lines.add(line(kind, ChatFormatting.AQUA, colored("depleted.word", ChatFormatting.RED)));
                lines.add(line("centrifuge", ChatFormatting.AQUA));
            }
            case MODERATOR -> {
                for (int i = 1; i <= 3; i++) lines.add(line(kind + "." + i, ChatFormatting.AQUA));
            }
            case PRODUCT -> {
                lines.add(line("half_heat", ChatFormatting.AQUA));
                lines.add(line("centrifuge", ChatFormatting.AQUA));
                lines.add(line("product", ChatFormatting.GREEN, nameOf(type)));
            }
            case BREEDER -> addBreeder(type, state, lines);
            case FUEL -> addFuel(type, state, milliseconds, lines);
        }
    }

    private static void addBreeder(RodType type, RodState state, List<Component> lines) {
        lines.add(line("breeder.1", ChatFormatting.AQUA, colored("breeder.enriched", ChatFormatting.WHITE)));
        lines.add(line("half_heat", ChatFormatting.AQUA));
        lines.add(line("breeder.2", ChatFormatting.AQUA, colored("moderated", ChatFormatting.RED)));
        lines.add(line("breeder.3", ChatFormatting.AQUA, colored("breeder.loss_word", ChatFormatting.YELLOW)));
        lines.add(line("breeder.4", ChatFormatting.AQUA));
        lines.add(line("breeder.5", ChatFormatting.AQUA));
        lines.add(line("breeder.product", ChatFormatting.GREEN, nameOf(type)));
        lines.add(line("breeder.needed", ChatFormatting.AQUA, white(state.durability()), colored("neutrons", ChatFormatting.LIGHT_PURPLE)));
        lines.add(line("breeder.loss", ChatFormatting.YELLOW, white(type.loss()), colored("neutrons", ChatFormatting.LIGHT_PURPLE)));
    }

    private static void addFuel(RodType type, RodState state, long milliseconds, List<Component> lines) {
        lines.add(line("fuel.1", ChatFormatting.AQUA, colored("fuel.emission_word", ChatFormatting.GREEN)));
        lines.add(line("fuel.2", ChatFormatting.AQUA, colored("fuel.self_word", ChatFormatting.GREEN)));
        lines.add(line("fuel.3", ChatFormatting.AQUA, colored("fuel.maximum_word", ChatFormatting.GREEN)));
        lines.add(line("fuel.4", ChatFormatting.AQUA, colored("fuel.factor_word", ChatFormatting.YELLOW)));
        if (state.isModerated()) lines.add(line("fuel.is_moderated", ChatFormatting.DARK_BLUE, colored("moderated", ChatFormatting.WHITE)));
        lines.add(line("fuel.remaining", ChatFormatting.AQUA, white(state.durability() / WEAR_PER_MINUTE)));

        Coolant coolant = COOLANTS.get((int) Math.floorMod(milliseconds / MILLISECONDS_PER_COOLANT, (long) COOLANTS.size()));
        FuelNumbers numbers = type.numbers().in(coolant);
        lines.add(line("fuel.with." + coolant.fluid(), ChatFormatting.AQUA));
        lines.add(line("fuel.emission", ChatFormatting.GREEN, white(numbers.emission()), perTick()));
        lines.add(line("fuel.self", ChatFormatting.GREEN, white(numbers.self()), perTick()));
        lines.add(line("fuel.maximum", ChatFormatting.GREEN, white(numbers.maximum()), perTick()));
        lines.add(line("fuel.factor", ChatFormatting.YELLOW, Component.literal("1/" + numbers.divider()).withStyle(ChatFormatting.WHITE)));
        if (coolant.moderates()) lines.add(line("fuel.gets_moderated", ChatFormatting.GREEN, colored("moderated", ChatFormatting.WHITE)));
        if (coolant.heatDivider() > 1) lines.add(line("fuel.heat", ChatFormatting.GREEN, "1/" + coolant.heatDivider()));
        if (numbers.isCritical()) lines.add(line("fuel.critical", ChatFormatting.RED, colored("fuel.critical_word", ChatFormatting.DARK_RED)));
    }

    /** What a breeder rod becomes, or what an enriched rod was. */
    private static Component nameOf(RodType type) {
        return GTReactors.rod(type.successor()).get().getName().withStyle(type.kind() == Kind.BREEDER ? ChatFormatting.WHITE : ChatFormatting.GREEN);
    }

    private static Component perTick() {
        return colored("neutrons_per_tick", ChatFormatting.LIGHT_PURPLE);
    }

    private static Component white(long number) {
        return Component.literal(Long.toString(number)).withStyle(ChatFormatting.WHITE);
    }

    private static MutableComponent colored(String key, ChatFormatting color) {
        return line(key, color);
    }

    private static MutableComponent line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.reactor_rod." + key, values).withStyle(color);
    }
}
