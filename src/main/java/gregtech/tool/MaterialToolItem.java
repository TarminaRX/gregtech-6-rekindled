package gregtech.tool;

import gregtech.block.ToolLevels;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.GTDataComponents;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolProperties.Effect;
import gregtech.tool.ToolProperties.RightClick;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * A tool whose head and handle can be of any material. There is one item for each kind of tool, and
 * {@link ToolMaterials} on the stack say what it is made of.
 *
 * <p>{@link ToolProperties} describe most tools completely. Only those that do something of their own need a subclass.
 */
public class MaterialToolItem extends Item {
    /** Fast enough to break anything of no hardness at once, whatever the tool is meant for. */
    private static final float INSTANT_SPEED = 10;
    private static final float SPEED_WITHOUT_MATERIAL = 1;
    private static final int BAR_WIDTH = 13;
    private static final float GREEN_HUE = 1 / 3F;

    private final ToolProperties properties;

    public MaterialToolItem(ToolProperties properties) {
        super(new Properties().stacksTo(1));
        this.properties = properties;
    }

    /**
     * Changes what a block that was mined with this tool drops.
     *
     * @param tool  the tool in its current state, which is newer than the one in the event
     * @param drops the dropped stacks; may be changed
     * @return how much work it was, in units of {@link ToolProperties.Wear#perConversion}
     */
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        return 0;
    }

    /** Whether it is the right kind of tool for a block, no matter how good it is. */
    protected boolean isMineable(BlockState state) {
        return state.is(properties.mineable());
    }

    public final ToolProperties properties() {
        return properties;
    }

    /** What blocks take it for when it is used on them. */
    public ToolProperties usedAs() {
        return properties;
    }

    public final ItemStack create(ToolMaterials materials) {
        ItemStack tool = new ItemStack(this);
        tool.set(GTDataComponents.TOOL_MATERIALS, materials);
        return tool;
    }

    /** False if it only lies in the hand, like an electric tool without any power. */
    public boolean isUsable(ItemStack tool) {
        return true;
    }

    /**
     * Pays for some work.
     *
     * @param amount what it costs, in the units of {@link ToolProperties.Wear}
     * @return how much of it wears the tool. Whatever has a battery pays with power instead
     */
    protected long pay(ItemStack tool, long amount) {
        return amount;
    }

    /** What is left when it breaks. */
    protected ItemStack remains(ToolMaterials materials, RandomSource random) {
        int quarterUnits = (int) (4 * properties.materialAmount() / MaterialUnits.UNIT);
        return MaterialItemLookup.stack("scrapGt", materials.head(), 1 + random.nextInt(1 + quarterUnits));
    }

    protected static int headQuality(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        return materials == null ? 0 : materials.head().toolQuality();
    }

    protected final int miningLevel(ItemStack tool) {
        return properties.baseQuality() + headQuality(tool);
    }

    /** Some materials give every tool this ability. */
    final boolean collectsDrops(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        return properties.has(Effect.COLLECTS_DROPS) || materials != null
                && (materials.head().hasTag(MaterialTags.AUTO_COLLECTING) || materials.handle().hasTag(MaterialTags.AUTO_COLLECTING));
    }

    private float miningSpeed(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        float materialSpeed = materials == null ? SPEED_WITHOUT_MATERIAL : materials.head().toolSpeed();
        return Math.max(Float.MIN_NORMAL, properties.speedMultiplier() * materialSpeed);
    }

    private float attackDamage(ItemStack tool) {
        return properties.attackDamage() + headQuality(tool);
    }

    @Override
    public float getDestroySpeed(ItemStack tool, BlockState state) {
        if (state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0) return INSTANT_SPEED;
        if (!isMineable(state) || miningLevel(tool) < ToolLevels.requiredBy(state)) return 0;
        // Obsidian is the one block that gets faster to mine with every level.
        int bonus = state.is(Tags.Blocks.OBSIDIANS) ? Math.max(1, headQuality(tool) - 2) : 1;
        return miningSpeed(tool) * bonus * properties.speedFactor(state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack tool, BlockState state) {
        return getDestroySpeed(tool, state) > 0;
    }

    /** Does not break the tool yet, because {@link ToolDrops} still has to use it on the drops. */
    @Override
    public boolean mineBlock(ItemStack tool, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide) {
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness > 0) play(properties.sounds().mining(), level, pos);
            double wear = properties.wear().perBlock() * (double) hardness;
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
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        boolean golem = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath().contains("golem");
        return golem && properties.has(Effect.BREAKS_GOLEMS) ? damage : 0;
    }

    @Override
    public boolean hurtEnemy(ItemStack tool, LivingEntity target, LivingEntity attacker) {
        float recovery = target instanceof Creeper && properties.has(Effect.MASSACRES_CREEPERS) ? 1 / 3F : properties.recoveryFactor();
        target.invulnerableTime = Math.max(1, (int) (target.invulnerableTime * recovery));
        play(properties.sounds().hitting(), attacker.level(), target.blockPosition());
        if (attacker instanceof Player player) player.causeFoodExhaustion(properties.exhaustionPerHit());
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack tool, LivingEntity target, LivingEntity attacker) {
        ToolWear.addAndBreak(tool, properties.wear().perHit(), attacker);
    }

    @Override
    public boolean canPerformAction(ItemStack tool, ItemAbility ability) {
        return properties.rightClicks().stream().anyMatch(click -> click.ability() == ability);
    }

    /** Goes before the block's own reaction, so that working on a mold does not take something out of it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.isClientSide || context.getPlayer() == null || !(level.getBlockState(pos).getBlock() instanceof ToolTarget block)) {
            return InteractionResult.PASS;
        }
        return useOnTarget(tool, context, block, usedAs(), properties.wear().perUse());
    }

    /** @param wearPerUse what it costs at normal effort */
    protected final InteractionResult useOnTarget(ItemStack tool, UseOnContext context, ToolTarget block, ToolProperties usedAs, long wearPerUse) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        long effort = block.useTool(usedAs, context);
        if (effort <= 0) return InteractionResult.PASS;
        long wear = MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, wearPerUse, Rounding.UP);
        ToolWear.addAndBreak(tool, wear, context.getPlayer());
        playUseSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    /** Only does something on the server, which tells everybody near. */
    private static void play(Supplier<SoundEvent> sound, Level level, BlockPos pos) {
        if (!level.isClientSide && sound.get() != SoundEvents.EMPTY) level.playSound(null, pos, sound.get(), SoundSource.PLAYERS, 1, 1);
    }

    protected final void playUseSound(Level level, BlockPos pos) {
        float randomPitch = 0.9F + level.random.nextFloat() * 0.2F;
        level.playSound(null, pos, properties.useSound().get(), SoundSource.BLOCKS, 1, randomPitch);
    }

    /** Things from the inventory are only put down on the server, which tells the client. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        boolean mayPlace = !context.getLevel().isClientSide && context.getPlayer() != null;
        if (mayPlace && properties.has(Effect.PLUGS_LEAKS) && InventoryPlacing.plugLeak(context)) return InteractionResult.SUCCESS;
        InteractionResult result = workGround(context);
        if (result != InteractionResult.PASS || !mayPlace) return result;
        return properties.placings().stream().anyMatch(placing -> placing.test(context)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private InteractionResult workGround(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getClickedFace() == Direction.DOWN || !level.getBlockState(pos.above()).isAir()) return InteractionResult.PASS;
        for (RightClick click : properties.rightClicks()) {
            BlockState result = level.getBlockState(pos).getToolModifiedState(context, click.ability(), false);
            if (result == null) continue;
            level.playSound(context.getPlayer(), pos, click.sound(), SoundSource.BLOCKS, 1, 1);
            if (!level.isClientSide) {
                level.setBlock(pos, result, Block.UPDATE_ALL_IMMEDIATE);
                if (context.getPlayer() != null) {
                    ToolWear.addAndBreak(context.getItemInHand(), click.wear(), context.getPlayer());
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack tool) {
        return tool.has(GTDataComponents.TOOL_MATERIALS);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack tool) {
        return hasCraftingRemainingItem(tool) ? ToolWear.afterCrafting(tool, properties.wear().perCraft()) : ItemStack.EMPTY;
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
        appendDescription(lines);
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (materials == null) return;
        appendMaterialText(tool, materials, lines);
    }

    protected final void appendDescription(List<Component> lines) {
        String description = getDescriptionId() + ".tooltip";
        if (Language.getInstance().has(description)) {
            lines.add(Component.translatable(description).withStyle(ChatFormatting.GRAY));
        }
    }

    protected final void appendMaterialText(ItemStack tool, ToolMaterials materials, List<Component> lines) {
        long maximum = ToolWear.maximum(tool);
        long remaining = maximum - ToolWear.current(tool);
        lines.add(line("durability", String.format("%,d", remaining), String.format("%,d", maximum)));
        lines.add(line("level", materials.head().displayName(), miningLevel(tool)));
        lines.add(line("melee_damage", attackDamage(tool), (attackDamage(tool) + 1) / 2));
        lines.add(line("mining_speed", miningSpeed(tool)));
        lines.add(line("crafting_uses", Math.ceilDiv(reserve(tool), properties.wear().perCraft())));
        if (collectsDrops(tool)) lines.add(line("collects_drops").withStyle(ChatFormatting.DARK_GRAY));
        if (properties.has(Effect.IGNORES_ARMOR)) lines.add(line("ignores_armor").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** How much work is left in it. */
    protected long reserve(ItemStack tool) {
        return ToolWear.maximum(tool) - ToolWear.current(tool);
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.tool." + key, values);
    }
}
