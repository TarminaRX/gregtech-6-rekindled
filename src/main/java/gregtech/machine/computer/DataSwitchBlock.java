package gregtech.machine.computer;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Holds 16 files on sticks or on a hard drive, and selector covers choose which one the machines next to it can read. */
public final class DataSwitchBlock extends BaseEntityBlock {
    public enum Kind {
        /** With a slot for each stick. */
        USB(UsbItems.STICK, UsbDrive.PLACES),
        /** With a single slot, for a hard drive. */
        HDD(UsbItems.HARD_DRIVE, 1);

        private final UsbItems media;
        private final int slots;

        Kind(UsbItems media, int slots) {
            this.media = media;
            this.slots = slots;
        }

        public UsbItems media() {
            return media;
        }

        public int slots() {
            return slots;
        }
    }

    private static final int TOOLTIPS = 5;
    private static final int FIRST_WARNING = 4;

    private final Kind kind;
    private final MachineDefinition definition;

    public DataSwitchBlock(Kind kind, MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition));
        this.kind = kind;
        this.definition = definition;
    }

    public Kind kind() {
        return kind;
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<DataSwitchBlock> codec() {
        throw new UnsupportedOperationException("Machines are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DataSwitchBlockEntity(pos, state);
    }

    /** A stick in the hand is copied, whether anything is on it or not. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!UsbItems.STICK.includes(held, 0)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DataSwitchBlockEntity port) port.copyFrom(held, hit.getDirection());
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DataSwitchBlockEntity port) player.openMenu(port, buffer -> buffer.writeEnum(kind));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DataSwitchBlockEntity port) port.dropContents();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line(kind == Kind.USB ? "usb" : "hdd", ChatFormatting.AQUA));
        for (int number = 1; number <= TOOLTIPS; number++) lines.add(line(Integer.toString(number), number < FIRST_WARNING ? ChatFormatting.AQUA : ChatFormatting.GOLD));
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.data_switch." + key).withStyle(color);
    }
}
