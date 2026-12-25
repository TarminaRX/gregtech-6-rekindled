package gregtech.bee;

import gregtech.registry.GTBees;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/** A bumblebee of one kind in one stage of its life. Its genes are {@link GTBees#GENES}. */
public final class BumblebeeItem extends Item {
    private static final int LEVELS = 4;
    private static final int HUNDRED = 100;

    private final BeeKind kind;
    private final BeeStage stage;

    public BumblebeeItem(BeeKind kind, BeeStage stage) {
        super(new Properties());
        this.kind = kind;
        this.stage = stage;
    }

    public BeeKind kind() {
        return kind;
    }

    public BeeStage stage() {
        return stage;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (!kind.description().isEmpty()) lines.add(line("description." + kind.path(), ChatFormatting.GRAY));
        lines.add(line("requirement", ChatFormatting.DARK_AQUA, white(text("likes." + kind.family().likes().name().toLowerCase(Locale.ROOT)))));
        Genes genes = stack.get(GTBees.GENES);
        if (genes == null) {
            lines.add(line("no_genes", ChatFormatting.RED));
            lines.add(line("no_genes.hint", ChatFormatting.DARK_AQUA));
            return;
        }
        lines.add(line("level", ChatFormatting.DARK_PURPLE, value(kind.level() + 1, ChatFormatting.LIGHT_PURPLE), value(LEVELS, ChatFormatting.LIGHT_PURPLE)));
        if (stage.isScanned()) describe(genes, lines);
        else lines.add(line("not_scanned", ChatFormatting.RED));
    }

    private static void describe(Genes genes, List<Component> lines) {
        lines.add(line("humidity", ChatFormatting.DARK_AQUA, white(genes.humidityMin()), white(genes.humidityMax())).append("   ")
                .append(line("temperature", ChatFormatting.RED, white(genes.temperatureMin()), white(genes.temperatureMax()))));
        lines.add(line("offspring", ChatFormatting.GREEN, white(genes.offspring())).append("   ")
                .append(line("life", ChatFormatting.GOLD, white(genes.lifeSpan()))));
        lines.add(line("work_force", ChatFormatting.YELLOW, white(percent(genes.workForce()))).append("   ")
                .append(line("aggressiveness", ChatFormatting.RED, white(percent(genes.aggressiveness())))));
        lines.add(either("active", genes.dayActive(), "day", genes.nightActive(), "night"));
        lines.add(either("weather", genes.rainproof(), "rain", genes.stormproof(), "storm"));
        lines.add(either("place", genes.outsideActive(), "outside", genes.insideActive(), "inside"));
    }

    /** What it can do: both, one of the two, or nothing. */
    private static Component either(String key, boolean first, String firstName, boolean second, String secondName) {
        if (first && second) return line(key + ".both", ChatFormatting.AQUA);
        if (!first && !second) return line(key + ".neither", ChatFormatting.RED);
        return line(key + "." + (first ? firstName : secondName), ChatFormatting.DARK_PURPLE);
    }

    static String percent(int tenThousandths) {
        return "%d.%02d".formatted(tenThousandths / HUNDRED, tenThousandths % HUNDRED);
    }

    private static MutableComponent white(Object value) {
        return value(value, ChatFormatting.WHITE);
    }

    private static MutableComponent value(Object value, ChatFormatting color) {
        return (value instanceof MutableComponent text ? text : Component.literal(String.valueOf(value))).withStyle(color);
    }

    private static MutableComponent text(String key) {
        return Component.translatable("tooltip.gregtech.bumblebee." + key);
    }

    private static MutableComponent line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.bumblebee." + key, values).withStyle(color);
    }
}
