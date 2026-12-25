package gregtech.tool;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;

/** Makes a spark now and then. It wears every time. */
public final class FlintAndTinderItem extends MaterialToolItem {
    private static final String BURNING = "PROPERTIES.BURNING";
    private static final int ALWAYS = 100;
    /** That of flint and steel. */
    private static final int USUAL_CHANCE = 30;
    private static final int CHANCE_IF_FLAMMABLE = USUAL_CHANCE + (ALWAYS - USUAL_CHANCE) / 2;

    public FlintAndTinderItem() {
        super(ToolTypes.FLINT_AND_TINDER);
    }

    /** In percent. What breaks at once at least works. */
    static int chanceOf(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (materials == null || materials.head().toolDurability() <= 1) return ALWAYS;
        Material head = materials.head();
        return head.hasTag(MaterialTags.FLAMMABLE) || head.hasTag(BURNING) ? CHANCE_IF_FLAMMABLE : USUAL_CHANCE;
    }

    @Override
    public boolean canPerformAction(ItemStack tool, ItemAbility ability) {
        return ability == ItemAbilities.FIRESTARTER_LIGHT || super.canPerformAction(tool, ability);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        if (context.getLevel().isClientSide || context.getPlayer() == null || Sparks.isObstructed(context)) return InteractionResult.PASS;
        if (context.getLevel().random.nextInt(ALWAYS) < chanceOf(tool)) Sparks.light(context);
        ToolWear.addAndBreak(tool, properties().wear().perUse(), context.getPlayer());
        Sparks.playIgniting(context.getLevel(), context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    /** Creepers do not wait for luck. */
    @Override
    public boolean onLeftClickEntity(ItemStack tool, Player player, Entity target) {
        if (player.level().isClientSide || !Sparks.lightCreeper(target)) return false;
        ToolWear.addAndBreak(tool, properties().wear().perUse(), player);
        return true;
    }

    @Override
    protected void appendToolText(ItemStack tool, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendToolText(tool, context, lines, flag);
        lines.add(Component.translatable("tooltip.gregtech.tool.spark_chance", chanceOf(tool)).withStyle(ChatFormatting.GRAY));
    }
}
