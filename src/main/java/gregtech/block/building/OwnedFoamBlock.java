package gregtech.block.building;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Construction foam that remembers whose it is. Once it is dry, nobody else can break it. Explosions do not ask, and
 * whoever places it again is the new owner.
 */
public final class OwnedFoamBlock extends Block implements EntityBlock, Foamable {
    public static final BooleanProperty DRY = BooleanProperty.create("dry");
    /** Foam without an owner looks different. */
    public static final BooleanProperty OWNED = BooleanProperty.create("owned");
    /** The original does not even look before this many ticks have passed, and then rolls the dice every tick. */
    private static final int SHORTEST_DRYING = 100;
    private static final int AVERAGE_DRYING = 5900;
    private static final float SLOWEST_PROGRESS = 0.0001F;
    private static final int LIGHT_BLOCKED = 15;
    private static final int LIGHT_BLOCKED_WHILE_FRESH = 3;

    public OwnedFoamBlock() {
        // How hard it is depends on whether it is dry, see getDestroyProgress and getExplosionResistance.
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).requiresCorrectToolForDrops()
                .strength(BuildingKind.FOAM.hardness(false), BuildingKind.FOAM.resistance(false)));
        registerDefaultState(defaultBlockState().setValue(DRY, false).setValue(OWNED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DRY, OWNED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OwnedFoamBlockEntity(pos, state);
    }

    /** Sprays a block of it, and returns whether that worked. */
    static boolean place(Level level, BlockPos pos, Player player, DyeColor color, BlockState fresh) {
        if (!level.setBlock(pos, fresh.setValue(OWNED, true), UPDATE_ALL)) return false;
        if (level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity foam) foam.set(color, player.getUUID());
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.getValue(DRY) && !oldState.is(this)) level.scheduleTick(pos, this, dryingTime(level.random));
    }

    /** As if there was a chance of one in 5900 every tick, but without having to ask every tick. */
    private static int dryingTime(RandomSource random) {
        return SHORTEST_DRYING + (int) Math.ceil(Math.log(1 - random.nextDouble()) / Math.log1p(-1D / AVERAGE_DRYING));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        dryFoam(level, pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (state.getValue(OWNED) && placer instanceof Player && level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity foam) {
            foam.set(foam.color(), placer.getUUID());
        }
    }

    static boolean mayUse(BlockGetter level, BlockPos pos, BlockState state, Player player) {
        return !state.getValue(OWNED) || !state.getValue(DRY)
                || !(level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity foam) || foam.belongsTo(player);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!state.getValue(DRY)) return 1;
        return mayUse(level, pos, state, player) ? Math.max(super.getDestroyProgress(state, player, level, pos), SLOWEST_PROGRESS) : 0;
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return (state.getValue(DRY) ? BuildingKind.FOAM : BuildingKind.FRESH_FOAM).resistance(false);
    }

    @Override
    public boolean hasFoam(Level level, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public boolean dryFoam(Level level, BlockPos pos, BlockState state) {
        return !state.getValue(DRY) && level.setBlock(pos, state.setValue(DRY, true), UPDATE_ALL);
    }

    @Override
    public boolean removeFoam(Level level, BlockPos pos, BlockState state, Player player) {
        return mayUse(level, pos, state, player) && level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(DRY) ? LIGHT_BLOCKED : LIGHT_BLOCKED_WHILE_FRESH;
    }

    // Its item keeps the colour and whether it is dry, but not the owner

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof OwnedFoamBlockEntity foam) {
            drops.stream().filter(stack -> stack.is(asItem())).forEach(stack -> describe(stack, state, foam));
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity foam) describe(stack, state, foam);
        return stack;
    }

    private static void describe(ItemStack stack, BlockState state, OwnedFoamBlockEntity foam) {
        CompoundTag tag = new CompoundTag();
        foam.saveColor(tag);
        tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(foam.getType()).toString());
        stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
        stack.update(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY,
                properties -> properties.with(DRY, state).with(OWNED, state));
    }

    /** The colour of the foam in an item, as RGB. */
    public static int colorOf(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY);
        return BuildingKind.rgb(OwnedFoamBlockEntity.readColor(data.copyTag()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Boolean isOwned = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(OWNED);
        if (Boolean.TRUE.equals(isOwned)) lines.add(Component.translatable("tooltip.gregtech.container.owner_controlled").withStyle(ChatFormatting.GOLD));
    }
}
