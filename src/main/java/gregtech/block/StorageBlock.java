package gregtech.block;

import com.mojang.serialization.MapCodec;
import gregtech.GregTech;
import gregtech.machine.Climate;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;
import java.util.stream.Stream;

/**
 * A block or a crate full of one material. It falls if it is loose, burns, and blows up, all like what is in it.
 *
 * <p>There are ten thousand of these, so whatever they have in common is code and not a file for each.
 */
public final class StorageBlock extends Block implements Fallable {
    private static final String ALKALI_METAL = "ATOMIC.ALKALI_METAL";
    private static final String BURNING = "PROPERTIES.BURNING";
    private static final int DELAY = 2;
    private static final int FLAMMABILITY = 100;
    private static final int FLAMMABILITY_WHEN_BURNING = 200;
    private static final float DAMAGE_PER_BLOCK = 2;
    private static final int HIGHEST_DAMAGE = 40;
    private static final int FREEZING_POINT = 273;
    private static final int BOILING_POINT = FREEZING_POINT + 100;
    private static final int NEXT_TO_FIRE = FREEZING_POINT + 200;
    private static final int NEXT_TO_LAVA = FREEZING_POINT + 500;
    /** How strong an explosion is for each unit of material, by what sets it off. */
    private static final float POWER_IN_EXPLOSION = 0.7F;
    private static final float POWER_OF_EXPLOSIVES = 0.5F;
    private static final float POWER_OF_OTHERS = 0.33F;

    private final StorageBlockType type;
    private final Material material;

    StorageBlock(StorageBlockType type, Material material, Properties properties) {
        super(properties);
        this.type = type;
        this.material = material;
    }

    public StorageBlockType type() {
        return type;
    }

    public Material material() {
        return material;
    }

    @Override
    protected MapCodec<StorageBlock> codec() {
        return simpleCodec(properties -> new StorageBlock(type, material, properties));
    }

    /** It drops itself, unless a data pack has a loot table for it. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getLevel().getServer().reloadableRegistries().getLootTable(getLootTable()) != LootTable.EMPTY) return super.getDrops(state, params);
        Float explosionRadius = params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS);
        if (explosionRadius != null && params.getLevel().getRandom().nextFloat() > 1 / explosionRadius) return List.of();
        return List.of(new ItemStack(this));
    }

    // Whether it can be put somewhere

    /** Antimatter needs a trap, and nothing solid stays where it would melt. A crate keeps even that together. */
    public boolean canBePlaced(Level level, BlockPos pos) {
        return !material.hasTag(MaterialTags.ANTIMATTER) && (type.isCrate() || material.meltingPoint() > temperature(level, pos));
    }

    private static long temperature(Level level, BlockPos pos) {
        long temperature = Climate.temperature(level, pos);
        for (BlockPos near : Stream.concat(Stream.of(pos), Direction.stream().map(pos::relative)).toList()) {
            if (!level.isLoaded(near)) continue;
            BlockState state = level.getBlockState(near);
            if (state.is(Blocks.LAVA)) temperature = Math.max(temperature, NEXT_TO_LAVA);
            else if (state.getBlock() instanceof BaseFireBlock) temperature = Math.max(temperature, NEXT_TO_FIRE);
        }
        return temperature;
    }

    // Falling, and reacting to heat and water

    private boolean isDust() {
        return isDust(type);
    }

    private static boolean isDust(StorageBlockType type) {
        return type.form().hasTag(MaterialTags.DUST_BASED_FORM);
    }

    private boolean isExplosive() {
        return material.hasTag(MaterialTags.EXPLOSIVE);
    }

    private boolean reacts() {
        return isDust() || isExplosive() || material.hasTag(MaterialTags.FLAMMABLE) || material.hasTag(ALKALI_METAL);
    }

    private void scheduleTick(LevelAccessor level, BlockPos pos) {
        if (type.body().falls() || reacts()) level.scheduleTick(pos, this, DELAY);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        scheduleTick(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        scheduleTick(level, pos);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (type.body().falls() && pos.getY() >= level.getMinBuildHeight() && FallingBlock.isFree(level.getBlockState(pos.below()))) {
            FallingBlockEntity.fall(level, pos, state).setHurtsEntities(DAMAGE_PER_BLOCK, HIGHEST_DAMAGE);
            return;
        }
        boolean ignites = (isDust() || isExplosive()) && material.hasTag(MaterialTags.FLAMMABLE) && temperature(level, pos) > BOILING_POINT;
        if (ignites || material.hasTag(ALKALI_METAL) && drinksWater(level, pos)) {
            level.removeBlock(pos, false);
            explode(level, pos, isExplosive() ? POWER_OF_EXPLOSIVES : POWER_OF_OTHERS);
        }
    }

    private static boolean drinksWater(Level level, BlockPos pos) {
        boolean found = false;
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            BlockState state = level.getBlockState(neighbour);
            if (!state.is(Blocks.WATER) || !state.getFluidState().is(FluidTags.WATER)) continue;
            // removeBlock would leave the water.
            level.setBlockAndUpdate(neighbour, Blocks.AIR.defaultBlockState());
            found = true;
        }
        return found;
    }

    // Fire and explosions

    /** Whether it goes off as soon as an explosion reaches it, which is why it does not resist one. */
    static boolean blowsUp(StorageBlockType type, Material material) {
        return material.hasTag(MaterialTags.EXPLOSIVE) || material.hasTag(MaterialTags.FLAMMABLE) && isDust(type);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        super.onBlockExploded(state, level, pos, explosion);
        if (level.isClientSide || !blowsUp(type, material)) return;
        try {
            explode(level, pos, POWER_IN_EXPLOSION);
        } catch (StackOverflowError error) {
            // One sets off the next, and there is no limit to how many there are.
            GregTech.LOGGER.warn("Too many explosions at once at {}", pos);
        }
    }

    private void explode(Level level, BlockPos pos, float powerPerUnit) {
        long amount = type.form().amount() > 0 ? type.form().amount() : MaterialUnits.UNIT;
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, powerPerUnit * amount / MaterialUnits.UNIT, true,
                Level.ExplosionInteraction.BLOCK);
    }

    /** Of a crate only the wood burns. */
    private int flammability() {
        if (type.isCrate()) return FLAMMABILITY;
        if (material.hasTag(MaterialTags.UNBURNABLE)) return 0;
        return (material.hasTag(MaterialTags.FLAMMABLE) ? FLAMMABILITY : 0) + (material.hasTag(BURNING) ? FLAMMABILITY_WHEN_BURNING : 0);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability();
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability();
    }

    /** Fire on top of it never goes out if the material feeds it without being used up. */
    @Override
    public boolean isFireSource(BlockState state, LevelReader level, BlockPos pos, Direction side) {
        return !type.isCrate() && material.hasTag(MaterialTags.FLAMMABLE) && material.hasTag(MaterialTags.UNBURNABLE);
    }
}
