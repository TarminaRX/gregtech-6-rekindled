package gregtech.logistics;

import gregtech.GregTech;
import gregtech.cover.Cover;
import gregtech.cover.CoverPicture;
import gregtech.cover.CoverSide;
import gregtech.pipe.ConnectorBlock;
import gregtech.tool.ToolProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/** Hangs on a part of a logistics network, which reads it once in a second. By itself it does nothing. */
abstract class LogisticsCover extends Cover {
    private static final CoverPicture BASE = picture("base", false);

    static CoverPicture picture(String name, boolean glows) {
        return new CoverPicture(GregTech.id("block/cover/logistics/" + name), -1, glows);
    }

    @Override
    protected boolean fits(CoverSide side) {
        return LogisticsNodes.connects(side.covers().host());
    }

    /** It takes the place of a connection. */
    @Override
    protected void onPlaced(CoverSide side) {
        BlockEntity host = side.covers().host();
        if (host.getBlockState().getBlock() instanceof ConnectorBlock connector && ConnectorBlock.isConnected(host.getBlockState(), side.side())) {
            connector.disconnect(host.getLevel(), host.getBlockPos(), side.side());
        }
    }

    @Override
    protected boolean allowsConnecting(CoverSide side) {
        return false;
    }

    @Override
    protected boolean blocksClicks() {
        return false;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        return LEAVE_TO_BLOCK;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        if (face != Face.FRONT) return holder(design);
        List<CoverPicture> pictures = new ArrayList<>(List.of(BASE));
        pictures.addAll(surface(design));
        return pictures;
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return List.of(BASE);
    }

    @Override
    public boolean showsConnection() {
        return false;
    }

    static Component message(String key, Object... values) {
        return Component.translatable("message.gregtech.logistics." + key, values);
    }
}
