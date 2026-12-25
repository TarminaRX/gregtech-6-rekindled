package gregtech.machine.extender;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.pipe.item.ItemGateway;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A block that stands for another one next to it. Pipes, hoppers and covers use what is behind it as if it was here. */
public abstract class RelayBlock extends BaseEntityBlock implements ItemGateway {
    /** What one of these remembers in the world. */
    public enum Kind {PLAIN, CONTROLLER, ITEM_FILTER, FORM_FILTER}

    private final MachineDefinition definition;
    private final Kind kind;
    private final int color;
    private final RelayModes modes;

    protected RelayBlock(MachineDefinition definition, Kind kind) {
        super(MachineBlock.propertiesOf(definition));
        this.definition = definition;
        this.kind = kind;
        this.color = definition.parameters().getInt("gt.color");
        this.modes = new RelayModes(definition.parameters().getInt("gt.mode"));
    }

    /**
     * Where a side leads to.
     *
     * @param side null for access without a direction
     * @return null if that leads nowhere
     */
    abstract @Nullable Direction targetOf(BlockState state, @Nullable Direction side);

    public final MachineDefinition definition() {
        return definition;
    }

    public final Kind kind() {
        return kind;
    }

    /** The colour of the material as RGB. */
    public final int color() {
        return color;
    }

    public final RelayModes modes() {
        return modes;
    }

    @Override
    protected final MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Extenders are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public final BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case PLAIN -> new ExtenderBlockEntity(pos, state);
            case CONTROLLER -> new ExtenderControllerBlockEntity(pos, state);
            case ITEM_FILTER -> new ItemFilterBlockEntity(pos, state);
            case FORM_FILTER -> new FormFilterBlockEntity(pos, state);
        };
    }

    /** Only redstone needs to be looked at all the time. Everything else waits until somebody asks. */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !modes.relaysRedstone() ? null
                : (tickLevel, pos, tickState, extender) -> ((ExtenderBlockEntity) extender).relayRedstone();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FilterBlockEntity<?> filter)) return InteractionResult.PASS;
        if (!level.isClientSide) player.openMenu(filter, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // Redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return modes.relaysRedstone();
    }

    /** @param direction from whoever asks to this block */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return modes.relaysRedstone() && level.getBlockEntity(pos) instanceof ExtenderBlockEntity extender ? extender.signalAt(direction.getOpposite()) : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return modes.relaysRedstone();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ExtenderBlockEntity extender ? extender.comparatorSignal() : 0;
    }

    // Tooltip

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (modes.relaysEverything()) {
            lines.add(line("everything", ChatFormatting.AQUA));
        } else {
            if (modes.relaysItems()) lines.add(line("items", ChatFormatting.AQUA));
            if (modes.relaysFluids()) lines.add(line("fluids", ChatFormatting.AQUA));
        }
        lines.add(line("exclusive", ChatFormatting.GOLD));
    }

    static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.extender." + key).withStyle(color);
    }
}
