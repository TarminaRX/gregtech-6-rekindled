package gregtech.machine.storage.mass;

import gregtech.machine.storage.shelf.ClickedSide;
import net.minecraft.world.phys.BlockHitResult;

/** The places on the front of a mass storage that react to clicks. */
enum FrontArea {
    /** The outermost pixels do nothing. */
    BORDER,
    /** Takes what is in the hand, like every other place without a button. */
    PANEL,
    /** The large field in the middle. With an empty hand, everything that fits goes in. */
    ITEM,
    TAKE_1(1), TAKE_4(4), TAKE_8(8), TAKE_16(16), TAKE_32(32), TAKE_64(64);

    /** The buttons from top to bottom, at 6 to 8, 9 to 11 and 12 to 14 pixels. */
    private static final FrontArea[] LEFT = {TAKE_8, TAKE_4, TAKE_1};
    private static final FrontArea[] RIGHT = {TAKE_64, TAKE_32, TAKE_16};
    private static final int BUTTONS_TOP = 6;
    private static final int BUTTON_DISTANCE = 3;
    private static final int BUTTON_HEIGHT = 2;

    private final int amount;

    FrontArea() {
        this(0);
    }

    FrontArea(int amount) {
        this.amount = amount;
    }

    /** How many items a button gives, or 0 if it is none. */
    int amount() {
        return amount;
    }

    static FrontArea at(BlockHitResult hit) {
        return at(ClickedSide.of(hit));
    }

    static FrontArea at(ClickedSide place) {
        if (!place.isInside()) return BORDER;
        for (int row = 0; row < LEFT.length; row++) {
            int top = BUTTONS_TOP + row * BUTTON_DISTANCE;
            if (place.isWithin(1, 3, top, top + BUTTON_HEIGHT)) return LEFT[row];
            if (place.isWithin(13, 15, top, top + BUTTON_HEIGHT)) return RIGHT[row];
        }
        return place.isWithin(4, 12, BUTTONS_TOP, 15) ? ITEM : PANEL;
    }
}
