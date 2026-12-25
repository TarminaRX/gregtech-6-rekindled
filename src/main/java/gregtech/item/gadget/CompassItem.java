package gregtech.item.gadget;

import gregtech.registry.GTGadgets;
import gregtech.tool.PocketToolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** A compass that points to one of five things. Whoever sneaks and uses it on a block switches to the next one. */
public final class CompassItem extends Item {
    /** What it points to, in the order of the original. */
    public enum Target {
        NORTH("Compass (NORTH)", "Points to Zed Negative"),
        FACE("Compass (FACE)", "Points into the direction you look"),
        SPAWN("Compass (SPAWN)", "Points to the World Spawn like a normal Compass"),
        CENTER("Compass (CENTER)", "Points towards the middle of the World"),
        DEATH("Compass (DEATH)", "Points to your last Death, if you did not Rage Quit");

        private final String englishName;
        private final String tooltip;

        Target(String englishName, String tooltip) {
            this.englishName = englishName;
            this.tooltip = tooltip;
        }

        public String englishName() {
            return englishName;
        }

        public String tooltip() {
            return tooltip;
        }

        Target next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final Target target;

    public CompassItem(Target target) {
        super(new Properties());
        this.target = target;
    }

    public Target target() {
        return target;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack compass, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null || !player.isShiftKeyDown()
                || !PocketToolItem.letsSwitch(context.getLevel(), context.getClickedPos())) return InteractionResult.PASS;
        player.setItemInHand(context.getHand(), compass.transmuteCopy(GTGadgets.compass(target.next()), compass.getCount()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack compass, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
        lines.add(Component.translatable("tooltip.gregtech.sneak_to_switch").withStyle(ChatFormatting.GRAY));
    }
}
