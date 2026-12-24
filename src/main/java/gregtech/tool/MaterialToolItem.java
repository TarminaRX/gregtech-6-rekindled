package gregtech.tool;

import gregtech.material.Material;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

import java.util.List;

/**
 * A tool whose head and handle can be of any material. There is one item for each kind of tool, and
 * {@link ToolMaterials} on the stack say what it is made of.
 */
public abstract class MaterialToolItem extends Item {
    /** Fast enough to break anything of no hardness at once, whatever the tool is meant for. */
    private static final float INSTANT_SPEED = 10;
    private static final float SPEED_WITHOUT_MATERIAL = 1;
    private static final int BAR_WIDTH = 13;
    private static final float GREEN_HUE = 1 / 3F;

    private final ToolProperties properties;

    protected MaterialToolItem(ToolProperties properties) {
        super(new Properties().stacksTo(1));
        this.properties = properties;
    }

    /** Whether this is the right tool for the block. All others cannot be broken with it at all. */
    protected abstract boolean isMineable(BlockState state);

    /** Whether a head of this material works for this tool. A wooden hammer, for example, would be a different tool. */
    public abstract boolean allowsHead(Material head);

    /**
     * Changes what a block that was mined with this tool drops.
     *
     * @param drops the dropped stacks; may be changed
     * @return how many items the tool worked on, each of which costs durability
     */
    protected abstract int convertDrops(Level level, BlockState state, List<ItemStack> drops);

    public final ToolProperties properties() {
        return properties;
    }

    public final ItemStack create(ToolMaterials materials) {
        ItemStack tool = new ItemStack(this);
        tool.set(GTDataComponents.TOOL_MATERIALS, materials);
        return tool;
    }

    protected static int miningLevel(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        return materials == null ? 0 : materials.head().toolQuality();
    }

    private float miningSpeed(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        float materialSpeed = materials == null ? SPEED_WITHOUT_MATERIAL : materials.head().toolSpeed();
        return Math.max(Float.MIN_NORMAL, properties.speedMultiplier() * materialSpeed);
    }

    private float attackDamage(ItemStack tool) {
        return properties.attackDamage() + miningLevel(tool);
    }

    @Override
    public float getDestroySpeed(ItemStack tool, BlockState state) {
        if (state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0) return INSTANT_SPEED;
        if (!isMineable(state) || miningLevel(tool) < requiredMiningLevel(state)) return 0;
        // Obsidian is the one block that gets faster to mine with every level.
        int bonus = state.is(Tags.Blocks.OBSIDIANS) ? Math.max(1, miningLevel(tool) - 2) : 1;
        return miningSpeed(tool) * bonus;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack tool, BlockState state) {
        return getDestroySpeed(tool, state) > 0;
    }

    /** The original's numbered harvest levels, as today's tags express them. */
    private static int requiredMiningLevel(BlockState state) {
        if (state.is(Tags.Blocks.NEEDS_NETHERITE_TOOL)) return 4;
        if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) return 3;
        if (state.is(BlockTags.NEEDS_IRON_TOOL)) return 2;
        return state.is(BlockTags.NEEDS_STONE_TOOL) ? 1 : 0;
    }

    /** Does not break the tool yet, because {@link ToolDrops} still has to use it on the drops. */
    @Override
    public boolean mineBlock(ItemStack tool, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide) {
            double wear = properties.wearPerBlock() * (double) state.getDestroySpeed(level, pos);
            ToolWear.add(tool, (long) Math.ceil(wear), miner);
        }
        return isCorrectToolForDrops(tool, state);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack tool) {
        AttributeModifier damage = new AttributeModifier(
                BASE_ATTACK_DAMAGE_ID, attackDamage(tool), AttributeModifier.Operation.ADD_VALUE);
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, damage, EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public boolean hurtEnemy(ItemStack tool, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof Player player) player.causeFoodExhaustion(properties.exhaustionPerHit());
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack tool, LivingEntity target, LivingEntity attacker) {
        ToolWear.addAndBreak(tool, properties.wearPerHit(), attacker);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack tool) {
        return tool.has(GTDataComponents.TOOL_MATERIALS);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack tool) {
        return hasCraftingRemainingItem(tool) ? ToolWear.afterCrafting(tool, properties.wearPerCraft()) : ItemStack.EMPTY;
    }

    /** Enchantments come from the material in the original, never from a table or book. */
    @Override
    public boolean supportsEnchantment(ItemStack tool, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack tool, ItemStack book) {
        return false;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }

    @Override
    public boolean isBarVisible(ItemStack tool) {
        return ToolWear.current(tool) > 0;
    }

    @Override
    public int getBarWidth(ItemStack tool) {
        return Math.round(BAR_WIDTH * remainingFraction(tool));
    }

    @Override
    public int getBarColor(ItemStack tool) {
        return Mth.hsvToRgb(remainingFraction(tool) * GREEN_HUE, 1, 1);
    }

    private static float remainingFraction(ItemStack tool) {
        return Math.clamp(1 - (float) ToolWear.current(tool) / ToolWear.maximum(tool), 0, 1);
    }

    @Override
    public void appendHoverText(ItemStack tool, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (materials == null) return;

        long maximum = ToolWear.maximum(tool);
        long remaining = maximum - ToolWear.current(tool);
        lines.add(line("durability", String.format("%,d", remaining), String.format("%,d", maximum)));
        lines.add(line("level", materials.head().displayName(), miningLevel(tool)));
        lines.add(line("melee_damage", attackDamage(tool), (attackDamage(tool) + 1) / 2));
        lines.add(line("mining_speed", miningSpeed(tool)));
        lines.add(line("crafting_uses", Math.ceilDiv(remaining, properties.wearPerCraft())));
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.tool." + key, values);
    }
}
