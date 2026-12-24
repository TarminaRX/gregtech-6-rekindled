package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.MachineRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Crushes ores and smashes stone instead of harvesting them, and does the work on an anvil. */
public final class HardHammerItem extends MaterialToolItem {
    private static final ToolProperties PROPERTIES =
            new ToolProperties("toolHeadHammer", 25, 50, 400, 200, 100, 5, 0.75F, 0.5F);
    private static final float SPAWNER_SPEED_BONUS = 128;

    public HardHammerItem() {
        super(PROPERTIES);
    }

    /** The original makes soft hammers out of the other materials. */
    @Override
    public boolean allowsHead(Material head) {
        return !head.hasTag(MaterialTags.WOOD) && !head.hasTag(MaterialTags.BOUNCY) && !head.hasTag(MaterialTags.STRETCHY);
    }

    @Override
    protected boolean isMineable(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || state.is(Tags.Blocks.GLASS_BLOCKS)
                || state.is(Tags.Blocks.GLASS_PANES)
                || state.is(BlockTags.ICE)
                || state.is(Blocks.SPAWNER)
                || state.getBlock() instanceof InfestedBlock
                || HammerRecipes.canSmash(state);
    }

    @Override
    public float getDestroySpeed(ItemStack tool, BlockState state) {
        float speed = super.getDestroySpeed(tool, state);
        return state.is(Blocks.SPAWNER) ? speed * SPAWNER_SPEED_BONUS : speed;
    }

    @Override
    protected int convertDrops(Level level, BlockState state, List<ItemStack> drops) {
        // A foreign block is crushed whole, whatever it would have dropped. In the original this does not apply to
        // blocks with a block entity, which included all of its own ores. Those crush what they drop.
        boolean dropsFirst = state.hasBlockEntity() || isOwnBlock(state);
        Optional<MachineRecipe> blockRecipe =
                dropsFirst ? Optional.empty() : findRecipe(level, HammerRecipes.itemFor(state));
        if (blockRecipe.isPresent()) {
            drops.clear();
            addResults(blockRecipe.get(), level, drops);
            return 1;
        }

        int conversions = 0;
        List<ItemStack> crushed = new ArrayList<>();
        for (ItemStack drop : List.copyOf(drops)) {
            Optional<MachineRecipe> recipe = findRecipe(level, drop);
            if (recipe.isEmpty()) continue;
            drops.remove(drop);
            conversions += drop.getCount();
            for (int i = 0; i < drop.getCount(); i++) addResults(recipe.get(), level, crushed);
        }
        drops.addAll(crushed);
        return conversions;
    }

    private static Optional<MachineRecipe> findRecipe(Level level, ItemStack stack) {
        return HammerRecipes.HAMMER.find(level, List.of(stack));
    }

    private static void addResults(MachineRecipe recipe, Level level, List<ItemStack> results) {
        recipe.roll(level.random, 1).stream().filter(result -> !result.isEmpty()).forEach(results::add);
    }

    private static boolean isOwnBlock(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(GregTech.MOD_ID);
    }

    /** Goes before the block's own reaction, so hammering an anvil does not put the hammer onto it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (level.isClientSide || context.getPlayer() == null || !(state.getBlock() instanceof Hammerable block)) {
            return InteractionResult.PASS;
        }
        long effort = block.hammer(context);
        if (effort <= 0) return InteractionResult.PASS;

        long wear = MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, properties().wearPerUse(), Rounding.UP);
        ToolWear.addAndBreak(tool, wear, context.getPlayer());
        float randomPitch = 0.9F + level.random.nextFloat() * 0.2F;
        level.playSound(null, context.getClickedPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1, randomPitch);
        return InteractionResult.SUCCESS;
    }

    /** Golems take double damage. */
    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        boolean golem = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath().contains("golem");
        return golem ? damage : 0;
    }

    @Override
    public boolean hurtEnemy(ItemStack tool, LivingEntity target, LivingEntity attacker) {
        // A heavy blow leaves the target untouchable for twice as long.
        target.invulnerableTime *= 2;
        return super.hurtEnemy(tool, target, attacker);
    }
}
