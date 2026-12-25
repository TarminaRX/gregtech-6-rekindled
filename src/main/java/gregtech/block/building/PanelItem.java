package gregtech.block.building;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A thin plate of a building block. It is no block, but a cover, see {@link PanelOfColor}. */
public final class PanelItem extends Item {
    private static final int STACK = 16;

    private final BuildingKind kind;
    private final DyeColor color;

    public PanelItem(BuildingKind kind, DyeColor color) {
        super(new Properties().stacksTo(STACK));
        this.kind = kind;
        this.color = color;
    }

    public BuildingKind kind() {
        return kind;
    }

    public DyeColor color() {
        return color;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (kind == BuildingKind.ASPHALT) lines.add(Component.translatable(ColoredBlock.SPEED_TOOLTIP).withStyle(ChatFormatting.AQUA));
    }
}
