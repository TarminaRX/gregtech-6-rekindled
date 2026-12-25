package gregtech.block;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTRocks;
import gregtech.resource.MaterialItemTags;
import gregtech.tool.ChiselItem;
import gregtech.tool.HardHammerItem;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.TriState;

import java.util.List;

/**
 * A block of rock in one of its shapes.
 *
 * <p>A chisel, a file and a hammer turn it into other shapes. Moss grows on some of them, spreads with bone meal, and is
 * gone once there is fire next to it.
 */
public class RockBlock extends Block implements ToolTarget, Hammerable, BonemealableBlock {
    /** What makes moss grow on it by hand. */
    public static final TagKey<Item> MOSS = TagKey.create(Registries.ITEM, GregTech.id("moss"));

    private static final int BURNING_TIME = 100;
    private static final int FIRE_SPREAD_SPEED = 3000;
    private static final int FULL_SIGNAL = 15;
    /** The effort of working on a whole block. Half a block takes half of it. */
    private static final long SHAPING = NORMAL_EFFORT;
    private static final long HITTING = 1000;
    /** Light at which mushrooms do not grow any more. */
    private static final int TOO_BRIGHT = 13;
    /** Where moss goes, one after the other: first straight on, then around the edges, then into the corners. */
    private static final int[][] SPREADING = {
            {0, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0},
            {0, -1, -1}, {0, -1, 1}, {-1, -1, 0}, {1, -1, 0}, {0, 1, -1}, {0, 1, 1}, {-1, 1, 0}, {1, 1, 0},
            {-1, 0, -1}, {1, 0, 1}, {1, 0, -1}, {-1, 0, 1},
            {-1, -1, -1}, {1, -1, 1}, {1, -1, -1}, {-1, -1, 1}, {-1, 1, -1}, {1, 1, 1}, {1, 1, -1}, {-1, 1, 1}};

    private final RockType rock;
    private final RockShape shape;

    public RockBlock(RockType rock, RockShape shape) {
        this(rock, shape, false);
    }

    RockBlock(RockType rock, RockShape shape, boolean isSlab) {
        super(rock.properties(shape, isSlab));
        this.rock = rock;
        this.shape = shape;
    }

    public final RockType rock() {
        return rock;
    }

    public final RockShape shape() {
        return shape;
    }

    /** The same block in another shape. */
    protected BlockState reshaped(BlockState state, RockShape other) {
        return GTRocks.rocks().get(rock).get(other).get().defaultBlockState();
    }

    protected boolean isWhole() {
        return true;
    }

    /** @return the effort if there was anything to change, otherwise 0 */
    private long reshape(Level level, BlockPos pos, RockShape other, long effort) {
        if (other == shape || !level.setBlock(pos, reshaped(level.getBlockState(pos), other), UPDATE_ALL)) return 0;
        return isWhole() ? effort : effort / 2;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) return 0;
        if (tool == ToolTypes.CHISEL) return reshape(context.getLevel(), context.getClickedPos(), shape.chiseled(), SHAPING);
        if (tool == ToolTypes.FILE) return reshape(context.getLevel(), context.getClickedPos(), shape.filed(), SHAPING);
        return tool == ToolTypes.HAND_DRILL ? reinforce(player, context) : 0;
    }

    /** Puts an iron rod of the player into bricks. It takes the last one there is. */
    private long reinforce(Player player, UseOnContext context) {
        if (shape != RockShape.BRICKS || !isWhole()) return 0;
        TagKey<Item> rods = TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), MaterialGroup.IRON_OR_STEEL.originalName()));
        Inventory inventory = player.getInventory();
        for (int slot = inventory.items.size() - 1; slot >= 0; slot--) {
            ItemStack rod = inventory.items.get(slot);
            if (!rod.is(rods)) continue;
            long effort = reshape(context.getLevel(), context.getClickedPos(), RockShape.REINFORCED_BRICKS, SHAPING);
            if (effort > 0) rod.consume(1, player);
            return effort;
        }
        return 0;
    }

    @Override
    public long hammer(UseOnContext context) {
        if (context.getPlayer() == null || context.getPlayer().isShiftKeyDown()) return 0;
        return reshape(context.getLevel(), context.getClickedPos(), shape.hammered(), HITTING);
    }

    /** A chisel works on the block while it takes it out, and a hammer smashes it instead of what it drops. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (tool != null && tool.getItem() instanceof ChiselItem) return List.of(new ItemStack(reshaped(state, shape.chiseled()).getBlock()));
        if (tool != null && tool.getItem() instanceof HardHammerItem) return List.of(new ItemStack(this));
        return super.getDrops(state, params);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (shape.withMoss() == shape || !held.is(MOSS)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            level.setBlock(pos, reshaped(state, shape.withMoss()), UPDATE_ALL);
            held.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return shape.isMossy();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return shape.isMossy();
    }

    /** Moss spreads to one block at a time, also to the stone of vanilla. */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        for (int[] offset : SPREADING) {
            BlockPos next = pos.offset(offset[0], offset[1], offset[2]);
            BlockState grown = grownOver(level.getBlockState(next));
            if (grown != null && level.setBlock(next, grown, UPDATE_ALL)) return;
        }
    }

    /** The block with moss on it, or null if there is some already, or none can grow. */
    private static BlockState grownOver(BlockState state) {
        if (state.is(Blocks.COBBLESTONE)) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS)) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (!(state.getBlock() instanceof RockBlock block) || block.shape.withMoss() == block.shape) return null;
        return block.reshaped(state, block.shape.withMoss());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        startToBurn(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        startToBurn(level, pos);
    }

    private void startToBurn(Level level, BlockPos pos) {
        if (shape.isMossy() && !level.isClientSide && isNextToFire(level, pos)) level.scheduleTick(pos, this, BURNING_TIME);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (shape.isMossy() && isNextToFire(level, pos)) level.setBlock(pos, reshaped(state, shape.withoutMoss()), UPDATE_ALL);
    }

    private static boolean isNextToFire(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }

    /** Fire likes moss and never goes out on it, but the stone stays. */
    @Override
    public boolean isFireSource(BlockState state, LevelReader level, BlockPos pos, Direction side) {
        return shape.isMossy() || super.isFireSource(state, level, pos, side);
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return shape.isMossy();
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return shape.isMossy() ? FIRE_SPREAD_SPEED : 0;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return shape == RockShape.REDSTONE_BRICKS;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return shape == RockShape.REDSTONE_BRICKS ? FULL_SIGNAL : 0;
    }

    /** Mushrooms only hold on to rough stone, and there even to half a block. */
    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos soil, Direction facing, BlockState plant) {
        if (!(plant.getBlock() instanceof MushroomBlock)) return TriState.DEFAULT;
        boolean isDark = !(level instanceof LevelReader reader) || reader.getRawBrightness(soil.relative(facing), 0) < TOO_BRIGHT;
        return shape.isRough() && isDark ? TriState.TRUE : TriState.FALSE;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (shape == RockShape.MOSSY_COBBLESTONE && entity instanceof LivingEntity && !entity.isInWater() && !entity.isShiftKeyDown()) {
            SlipperyMoss.slide(level, pos, entity);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (shape.isRough()) lines.add(line("mushrooms", ChatFormatting.GREEN));
        else lines.add(line("no_mushrooms", ChatFormatting.GOLD));
        if (shape.isMossy()) lines.add(line("bone_meal", ChatFormatting.DARK_GREEN));
        if (shape == RockShape.MOSSY_COBBLESTONE) lines.add(line("slippery", ChatFormatting.GOLD));
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.rock." + key).withStyle(color);
    }
}
