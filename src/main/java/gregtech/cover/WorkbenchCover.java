package gregtech.cover;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** A crafting table on the side of a block. */
public final class WorkbenchCover extends PanelCover {
    public WorkbenchCover(List<List<CoverPicture>> designs) {
        super(designs, true, false);
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (player.level().isClientSide) return true;
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new CraftingMenu(id, inventory, ContainerLevelAccess.create(side.level(), side.pos())) {
                    /** There is no crafting table here, which the usual one would look for. */
                    @Override
                    public boolean stillValid(Player user) {
                        return true;
                    }
                }, Component.translatable("container.crafting")));
        return true;
    }

    @Override
    public boolean showsConnection() {
        return false;
    }
}
