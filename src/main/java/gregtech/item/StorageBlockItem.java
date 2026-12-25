package gregtech.item;

import gregtech.block.StorageBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** The item of a storage block. It refuses to be placed where its material would melt. */
public final class StorageBlockItem extends MaterialBlockItem {
    public static final String WRONG_PLACE = "message.gregtech.wrong_environment";

    private final StorageBlock block;

    public StorageBlockItem(StorageBlock block) {
        super(block, block.type().form(), block.material());
        this.block = block;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (block.canBePlaced(context.getLevel(), context.getClickedPos())) return super.placeBlock(context, state);
        if (!context.getLevel().isClientSide && context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(Component.translatable(WRONG_PLACE), false);
        }
        return false;
    }
}
