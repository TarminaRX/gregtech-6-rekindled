package gregtech.logistics;

import gregtech.cover.CoverPicture;
import gregtech.cover.CoverSettings;
import gregtech.cover.CoverSide;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity.Kind;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Shows how many processors of one kind were busy, as a picture and as a redstone signal. */
public final class LogisticsDisplayCover extends LogisticsCover {
    private static final int MOST_LIGHTS = 10;
    private static final int STRONGEST_SIGNAL = 15;

    private final Kind kind;
    private final List<List<CoverPicture>> pictures;

    LogisticsDisplayCover(Kind kind) {
        this.kind = kind;
        String folder = "display/cpu_" + kind.name().toLowerCase(Locale.ROOT) + "/";
        pictures = IntStream.rangeClosed(0, MOST_LIGHTS).mapToObj(lights -> List.of(picture(folder + "underlay", false), picture(folder + lights, true))).toList();
    }

    /** As in the original, it is a second behind: this is what the last second was like. */
    void show(CoverSide side, LogisticsCoreBlockEntity core) {
        CoverSettings.setDesign(side, core.display(kind, MOST_LIGHTS));
        int signal = core.display(kind, STRONGEST_SIGNAL);
        if (side.value() == signal) return;
        CoverSettings.setValue(side, signal);
        CoverSettings.updateNeighbours(side);
    }

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return side.value();
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures.get(Math.clamp(design, 0, MOST_LIGHTS));
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("cover_controller"));
        lines.accept(Component.translatable("tooltip.gregtech.logistics.display"));
    }
}
