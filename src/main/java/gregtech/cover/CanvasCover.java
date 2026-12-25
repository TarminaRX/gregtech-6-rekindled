package gregtech.cover;

import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.stream.Stream;

/** Makes a side look like the block that a printer has put on the canvas. An empty one is just cloth. */
public final class CanvasCover extends Cover {
    private final List<CoverPicture> cloth;

    public CanvasCover(DyeColor color) {
        cloth = List.of(CoverPicture.of("canvas").colored(0xFF000000 | colorOf(color)));
    }

    /** The original's colours, which are stronger than those of wool. */
    private static int colorOf(DyeColor color) {
        return switch (color) {
            case BLACK -> 0x202020;
            case RED -> 0xFF0000;
            case GREEN -> 0x00FF00;
            case BROWN -> 0x604000;
            case BLUE -> 0x0000FF;
            case PURPLE -> 0x800080;
            case CYAN -> 0x00FFFF;
            case LIGHT_GRAY -> 0xC0C0C0;
            case GRAY -> 0x808080;
            case PINK -> 0xFFC0C0;
            case LIME -> 0x80FF80;
            case YELLOW -> 0xFFFF00;
            case LIGHT_BLUE -> 0x8080FF;
            case MAGENTA -> 0xFF00FF;
            case ORANGE -> 0xFF8000;
            case WHITE -> 0xFFFFFF;
        };
    }

    @Override
    public boolean isDecorative() {
        return true;
    }

    @Override
    protected SoundEvent placingSound() {
        return SoundEvents.WOOL_BREAK;
    }

    @Override
    protected SoundEvent removingSound() {
        return SoundEvents.WOOL_BREAK;
    }

    private static List<CoverPicture> pictureOn(CoverSide side) {
        return UsbData.of(side.stack(), UsbData.CANVAS).flatMap(CanvasPicture::read).map(block -> List.of(CoverPicture.copyOf(block))).orElse(List.of());
    }

    @Override
    public List<CoverPicture> surface(CoverSide side) {
        List<CoverPicture> picture = pictureOn(side);
        return picture.isEmpty() ? cloth : picture;
    }

    @Override
    public List<CoverPicture> plate(CoverSide side, Face face) {
        return face == Face.FRONT ? Stream.concat(cloth.stream(), pictureOn(side).stream()).toList() : cloth;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return cloth;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return cloth;
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return cloth;
    }
}
