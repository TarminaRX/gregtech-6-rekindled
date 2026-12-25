package gregtech.tool;

import gregtech.block.ToolLevels;
import gregtech.material.MaterialEnchantments.Leveled;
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
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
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
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jetbrains.annotations.Nullable;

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
    private static final String EMPTY = "Empty";

    private static final int BLOCKING_TICKS = 72_000;

    private final ToolProperties properties;
    private Boolean blocks;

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

    /** Some tools are raised to block a right click, as swords were. See {@link gregtech.tool.fight.Blocking}. */
    public final boolean canBlock() {
        if (blocks == null) blocks = OriginalToolStats.canBlock(this);
        return blocks;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!canBlock()) return super.use(level, player, hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack tool) {
        return canBlock() ? UseAnim.BLOCK : UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack tool, LivingEntity user) {
        return canBlock() ? BLOCKING_TICKS : 0;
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

    /** What this kind of tool has by itself, whatever its material gives. */
    protected List<Leveled> ownEnchantments(ItemStack tool) {
        return List.of();
    }

    /** What it has by its material, see {@link ToolEnchantments}. Nothing while it cannot be used, as in the original. */
    public final List<Leveled> materialEnchantments(ItemStack tool) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        // "Empty" heads cannot do anything in the original.
        if (materials == null || !isUsable(tool) || materials.head().name().equals(EMPTY)) return List.of();
        return ToolEnchantments.of(properties.enchantedAs(), materials.head(), ownEnchantments(tool));
    }

    @Override
    public int getEnchantmentLevel(ItemStack tool, Holder<Enchantment> enchantment) {
        int stored = super.getEnchantmentLevel(tool, enchantment);
        return stored > 0 ? stored : ToolEnchantments.levelOf(materialEnchantments(tool), enchantment);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack tool, RegistryLookup<Enchantment> lookup) {
        return ToolEnchantments.combine(materialEnchantments(tool), super.getAllEnchantments(tool, lookup), lookup);
    }

    /** The original never lets its tools shine. */
    @Override
    public boolean isFoil(ItemStack tool) {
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

    /** Enchantments come last, as in the original. Subclasses add their own lines in {@link #appendToolText}. */
    @Override
    public void appendHoverText(ItemStack tool, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        appendToolText(tool, context, lines, flag);
        appendEnchantments(tool, context, lines);
    }

    protected void appendToolText(ItemStack tool, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        appendDescription(lines);
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        appendMaterialText(tool, materials, lines);
    }

    /** Where the game of 1.7.10 lists what is stored on the stack. The game lists what really is stored there itself. */
    protected final void appendEnchantments(ItemStack tool, TooltipContext context, List<Component> lines) {
        if (context.registries() == null) return;
        var lookup = context.registries().lookup(Registries.ENCHANTMENT);
        if (lookup.isEmpty()) return;
        ItemEnchantments stored = tool.getTagEnchantments();
        for (Leveled enchantment : materialEnchantments(tool)) {
            lookup.get().get(ToolEnchantments.key(enchantment)).filter(holder -> stored.getLevel(holder) == 0)
                    .ifPresent(holder -> lines.add(Enchantment.getFullname(holder, enchantment.level())));
        }
    }

    /** What is special about the tool, in the original's words where it had the tool. */
    protected final void appendDescription(List<Component> lines) {
        if (OriginalToolStats.knows(this)) {
            for (String text : OriginalToolStats.linesBeforeNumbers(this)) lines.add(Component.literal(text));
            return;
        }
        String description = getDescriptionId() + ".tooltip";
        if (Language.getInstance().has(description)) {
            lines.add(Component.translatable(description).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The lines of the original's {@code MultiItemTool.addAdditionalToolTips}, with its colours. */
    protected final void appendMaterialText(ItemStack tool, @Nullable ToolMaterials materials, List<Component> lines) {
        float damage = attackDamage(tool);
        if (materials == null) {
            // A tool without materials, as in the creative tab, shows what its kind adds.
            lines.add(line("durability_multiplier", value(properties.durabilityMultiplier(), ChatFormatting.GREEN)));
            lines.add(line("base_level", value(properties.baseQuality(), ChatFormatting.YELLOW)));
            lines.add(line("melee_base_line", value(damage, ChatFormatting.BLUE).append(line("hearts", (damage + 1) / 2).withStyle(ChatFormatting.RED))));
            lines.add(line("speed_multiplier", value(properties.speedMultiplier(), ChatFormatting.LIGHT_PURPLE)));
            if (properties.has(Effect.COLLECTS_DROPS)) lines.add(line("collects_drops").withStyle(ChatFormatting.DARK_GRAY));
            if (properties.has(Effect.IGNORES_ARMOR)) lines.add(line("ignores_armor").withStyle(ChatFormatting.DARK_GRAY));
            appendUses(lines);
            return;
        }
        long maximum = ToolWear.maximum(tool);
        long remaining = maximum - ToolWear.current(tool);
        lines.add(line("durability_line", value(number(remaining) + " / " + number(maximum), ChatFormatting.GREEN)));
        lines.add(line("level", value(materials.head().displayName(), ChatFormatting.WHITE), miningLevel(tool)).withStyle(ChatFormatting.YELLOW));
        lines.add(line("melee_line", meleeDamage(damage)));
        lines.add(line("mining_speed", value(miningSpeed(tool), ChatFormatting.LIGHT_PURPLE)));
        lines.add(line("crafting_uses", value(Math.ceilDiv(reserve(tool), properties.wear().perCraft()), ChatFormatting.GREEN)));
        if (isUnburnable(materials)) lines.add(line("unburnable").withStyle(ChatFormatting.GREEN));
        if (collectsDrops(tool)) lines.add(line("collects_drops").withStyle(ChatFormatting.DARK_GRAY));
        if (properties.has(Effect.IGNORES_ARMOR)) lines.add(line("ignores_armor").withStyle(ChatFormatting.DARK_GRAY));
        appendUses(lines);
    }

    /** What it is used as, in the original's words. */
    private void appendUses(List<Component> lines) {
        for (String text : OriginalToolStats.linesAfterNumbers(this)) lines.add(Component.literal(text));
    }

    private static Component meleeDamage(float damage) {
        return value("+" + damage, ChatFormatting.BLUE).append(line("hearts", (damage + 1) / 2).withStyle(ChatFormatting.RED));
    }

    private static MutableComponent value(Object value, ChatFormatting colour) {
        return Component.literal(String.valueOf(value)).withStyle(colour);
    }

    /** As the original writes numbers: with "_" between thousands, from ten thousand on. */
    public static String number(long value) {
        if (value > -10_000 && value < 10_000) return Long.toString(value);
        String digits = Long.toString(Math.abs(value));
        StringBuilder text = new StringBuilder(value < 0 ? "-" : "");
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) text.append('_');
            text.append(digits.charAt(i));
        }
        return text.toString();
    }

    /** Tools of such a material do not burn as items, see {@link #canBeHurtBy}. */
    static boolean isUnburnable(ToolMaterials materials) {
        return materials.head().hasTag(MaterialTags.UNBURNABLE) || materials.handle().hasTag(MaterialTags.UNBURNABLE);
    }

    @Override
    public boolean canBeHurtBy(ItemStack tool, DamageSource source) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        boolean fire = source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
        return !(fire && materials != null && isUnburnable(materials)) && super.canBeHurtBy(tool, source);
    }

    /** How much work is left in it. */
    protected long reserve(ItemStack tool) {
        return ToolWear.maximum(tool) - ToolWear.current(tool);
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.tool." + key, values);
    }
}
