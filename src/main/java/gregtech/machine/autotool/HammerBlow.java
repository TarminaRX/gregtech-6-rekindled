package gregtech.machine.autotool;

import com.mojang.authlib.GameProfile;
import gregtech.GregTech;
import gregtech.block.RockBlock;
import gregtech.block.ToolLevels;
import gregtech.block.anvil.AnvilBlock;
import gregtech.machine.handwork.CoinageMoldBlock;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.MachineRecipe;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One blow of an automatic hammer against a block: the same as clicking on it with a hard hammer, or else as mining it.
 *
 * @param side the side of the block that it hits, always in the middle
 */
record HammerBlow(ServerLevel level, BlockPos pos, Direction side) {
    enum Result {
        /** It did something. */
        HIT,
        /** The block is one for hammers, but too hard for this one. */
        BOUNCED,
        /** There is nothing to hammer on. */
        MISSED
    }

    private static final int ENERGY_PER_HARDNESS = 50;
    /** What an anvil makes lands above it, because there is nobody to take it. */
    private static final double DROP_HEIGHT = 1.2;
    private static final double JUST_BESIDE_THE_MIDDLE = 1e-4;
    /** The hammers of blocks expect somebody to hold one. */
    private static final GameProfile NOBODY = new GameProfile(
            UUID.nameUUIDFromBytes("gregtech:automatic_hammer".getBytes(StandardCharsets.UTF_8)), "[GregTech Hammer]");

    Result strike(long energy, int quality) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof Hammerable block && click(block, state)) return Result.HIT;
        // Nothing breaks an anvil but wear. A mold for coins is one on its top.
        boolean isAnvil = state.getBlock() instanceof AnvilBlock || state.getBlock() instanceof CoinageMoldBlock && side == Direction.UP;
        if (isAnvil || !isForHammers(state)) return Result.MISSED;
        float hardness = state.getDestroySpeed(level, pos);
        if (ToolLevels.requiredBy(state) > quality || hardness < 0 || hardness * ENERGY_PER_HARDNESS > energy) return Result.BOUNCED;
        smash(state);
        return Result.HIT;
    }

    private boolean click(Hammerable block, BlockState state) {
        FakePlayer nobody = FakePlayerFactory.get(level, NOBODY);
        Inventory inventory = nobody.getInventory();
        inventory.clearContent();
        BlockHitResult hit = new BlockHitResult(hitLocation(state), side, pos, false);
        long effort = block.hammer(new UseOnContext(level, nobody, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit));
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack made = inventory.removeItemNoUpdate(slot);
            if (made.isEmpty()) continue;
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + DROP_HEIGHT, pos.getZ() + 0.5, made, 0, 0, 0));
        }
        return effort > 0;
    }

    /** The middle of an anvil's side belongs to the half that bends things widely. */
    private Vec3 hitLocation(BlockState state) {
        Vec3 middle = Vec3.atCenterOf(pos).relative(side, 0.5);
        if (!(state.getBlock() instanceof AnvilBlock) || side.getAxis() == Direction.Axis.Y) return middle;
        Direction front = state.getValue(AnvilBlock.FACING);
        if (side.getAxis() != front.getAxis()) return middle;
        double aside = front.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? JUST_BESIDE_THE_MIDDLE : -JUST_BESIDE_THE_MIDDLE;
        return AnvilBlock.isLongInX(state) ? middle.add(aside, 0, 0) : middle.add(0, 0, aside);
    }

    private static boolean isForHammers(BlockState state) {
        return state.is(ToolTypes.HARD_HAMMER.mineable()) || HammerRecipes.canSmash(state);
    }

    /** Crushes a block, or what it drops, like a hard hammer in somebody's hand. */
    private void smash(BlockState state) {
        List<ItemStack> drops = new ArrayList<>();
        // Those of vanilla and of other mods are crushed whole, see HardHammerItem.
        boolean dropsFirst = state.hasBlockEntity() || !(state.getBlock() instanceof RockBlock)
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(GregTech.MOD_ID);
        Optional<MachineRecipe> whole = dropsFirst ? Optional.empty() : recipeFor(HammerRecipes.itemFor(state));
        if (whole.isPresent()) {
            crush(whole.get(), drops);
        } else {
            for (ItemStack drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, ItemStack.EMPTY)) {
                Optional<MachineRecipe> recipe = recipeFor(drop);
                if (recipe.isEmpty()) drops.add(drop);
                else for (int i = 0; i < drop.getCount(); i++) crush(recipe.get(), drops);
            }
        }
        level.destroyBlock(pos, false);
        drops.forEach(drop -> Block.popResource(level, pos, drop));
    }

    private void crush(MachineRecipe recipe, List<ItemStack> results) {
        recipe.roll(level.random, 1).stream().filter(result -> !result.isEmpty()).forEach(results::add);
    }

    private Optional<MachineRecipe> recipeFor(ItemStack stack) {
        return HammerRecipes.HAMMER.find(level, List.of(stack));
    }
}
