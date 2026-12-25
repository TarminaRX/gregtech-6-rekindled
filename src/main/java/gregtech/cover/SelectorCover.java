package gregtech.cover;

/** Sets a block to a number, which it also shows. Without it, the block goes back to 0. */
abstract class SelectorCover extends FittingCover {
    static final int NUMBERS = Adjustable.HIGHEST + 1;
    private static final int NUMBER_BITS = NUMBERS - 1;

    @Override
    protected boolean fits(CoverSide side) {
        return side.host() instanceof Adjustable block && block.isAdjustable();
    }

    @Override
    protected void onRemoved(CoverSide side) {
        if (side.host() instanceof Adjustable block) block.adjust(0);
    }

    static int number(int design) {
        return design & NUMBER_BITS;
    }

    static void show(CoverSide side, int number) {
        side.setDesign(side.design() & ~NUMBER_BITS | number(number));
    }

    static void select(CoverSide side, int number) {
        if (!(side.host() instanceof Adjustable block)) return;
        block.adjust(number);
        show(side, number);
    }

    /** Another selector on the same block may have changed it. */
    static void showSetting(CoverSide side) {
        if (side.host() instanceof Adjustable block && block.setting() != Adjustable.UNKNOWN) show(side, block.setting());
    }
}
