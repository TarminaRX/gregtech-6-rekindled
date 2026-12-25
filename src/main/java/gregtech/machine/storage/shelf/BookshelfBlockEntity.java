package gregtech.machine.storage.shelf;

import gregtech.registry.GTMassStorage;
import gregtech.registry.GTTools;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Two rows of seven books on each side. Buttons and levers between them give a redstone signal. */
public final class BookshelfBlockEntity extends OpenShelfBlockEntity {
    public static final int SLOTS = 28;
    public static final int BOOKS_PER_ROW = 7;
    private static final int SLOTS_PER_SIDE = SLOTS / 2;
    private static final int PIXELS_PER_BOOK = 2;
    private static final float POINTS_PER_POWER = 12;
    private static final String SIGNAL_TAG = "signal_ticks";
    private static final int BUTTON_TICKS = 120;
    /** Until somebody switches it off. */
    private static final int FOREVER = -1;

    private int signalTicks;

    public BookshelfBlockEntity(BlockPos pos, BlockState state) {
        super(GTMassStorage.BOOKSHELF_ENTITY.get(), pos, state, SLOTS, 1);
    }

    @Override
    protected boolean fits(ItemStack stack) {
        return BookLook.fits(stack);
    }

    /** What works or closes a gap stays where it is. */
    @Override
    protected boolean isFixed(ItemStack stack) {
        return isButton(stack) || isSwitch(stack) || stack.is(Items.COBBLESTONE);
    }

    private static boolean isButton(ItemStack stack) {
        return stack.is(ItemTags.BUTTONS);
    }

    private static boolean isSwitch(ItemStack stack) {
        return stack.is(Items.LEVER) || stack.is(Items.REDSTONE_TORCH);
    }

    /** Which book somebody clicks, or -1 if it is none. Seen from the front, books count from the right. */
    static int slotAt(Direction facing, Direction side, ClickedSide place) {
        if (side.getAxis() != facing.getAxis() || !place.isInside()) return -1;
        int book = BOOKS_PER_ROW - 1 - Math.clamp((long) ((place.x() - 1) / PIXELS_PER_BOOK), 0, BOOKS_PER_ROW - 1);
        int row = place.y() < 8 ? 0 : BOOKS_PER_ROW;
        return (side == facing ? 0 : SLOTS_PER_SIDE) + row + book;
    }

    void click(Player player, int slot) {
        ItemStack stack = stacks().get(slot);
        if (stack.isEmpty()) {
            put(player, slot);
        } else if (!player.isSecondaryUseActive() && isButton(stack)) {
            signal(BUTTON_TICKS);
        } else if (!player.isSecondaryUseActive() && isSwitch(stack)) {
            signal(signalTicks == 0 ? FOREVER : 0);
        } else {
            take(player, slot);
        }
    }

    private void signal(int ticks) {
        signalTicks = ticks;
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1);
        updateSignal();
    }

    private void updateSignal() {
        setChanged();
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    boolean givesSignal() {
        return signalTicks != 0;
    }

    void tick() {
        if (signalTicks > 0 && --signalTicks == 0) updateSignal();
    }

    /** A full one has more than twice the power of a bookshelf of Minecraft, and with enchanted books twice that. */
    float enchantingPower() {
        int points = 0;
        for (ItemStack stack : stacks()) points += BookLook.enchantingPoints(stack);
        return points / POINTS_PER_POWER;
    }

    long useTool(ToolProperties tool, UseOnContext context) {
        Vec3 where = context.getClickLocation().subtract(Vec3.atLowerCornerOf(worldPosition));
        int slot = slotAt(getBlockState().getValue(BookshelfBlock.FACING), context.getClickedFace(), ClickedSide.of(context.getClickedFace(), where));
        if (slot < 0 || stacks().get(slot).isEmpty()) return 0;
        if (tool == ToolTypes.MAGNIFYING_GLASS) {
            ToolTarget.tell(context, stacks().get(slot).getDisplayName());
            return ToolTarget.LOOKING;
        }
        boolean arePincers = context.getItemInHand().is(GTTools.usableAs("pincers"));
        return arePincers && context.getPlayer() != null && take(context.getPlayer(), slot) ? ToolTarget.LOOKING : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(SIGNAL_TAG, signalTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        signalTicks = tag.getInt(SIGNAL_TAG);
    }
}
