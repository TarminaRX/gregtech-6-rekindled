package gregtech.food.sandwich;

import gregtech.fluid.FluidContainers;
import gregtech.machine.tank.TapFillable;
import gregtech.registry.GTFood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Optional;

/** Holds the ingredients of sandwiches. Clients know all of them, because everybody can see them. */
public final class SandwichBlockEntity extends BlockEntity implements TapFillable {
    private static final String KEY = "sandwich";
    private static final int PORTIONS_PER_BOTTLE = 4;

    private Sandwich sandwich = Sandwich.ordinary();

    public SandwichBlockEntity(BlockPos pos, BlockState state) {
        super(GTFood.SANDWICH_ENTITY.get(), pos, state);
    }

    public Sandwich sandwich() {
        return sandwich;
    }

    public void setSandwich(Sandwich sandwich) {
        this.sandwich = sandwich;
        setChanged();
        if (level == null || level.isClientSide) return;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        // Redstone on it powers the block below as well.
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(worldPosition.below(), getBlockState().getBlock());
    }

    /** Puts something on top. @return how many pieces of it are gone, which is up to the caller */
    public int add(ItemStack ingredient) {
        Optional<Sandwich.Extended> extended = sandwich.with(ingredient);
        if (extended.isEmpty() || level == null) return 0;
        setSandwich(extended.get().sandwich());
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2F, 1 + level.random.nextFloat());
        return extended.get().used();
    }

    /** A tap pours sauce on it as if it came out of a bottle. */
    @Override
    public int pourIn(FluidStack added) {
        Optional<FluidContainers.Filled> bottle = FluidContainers.fill(new ItemStack(Items.GLASS_BOTTLE), added);
        if (bottle.isEmpty()) return 0;
        int needed = Math.ceilDiv(bottle.get().amount() * sandwich.count(), PORTIONS_PER_BOTTLE);
        if (needed > added.getAmount()) return 0;
        // The original hands over a single bottle, so more than four sandwiches get no sauce from a tap.
        return add(bottle.get().container()) > 0 ? needed : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        Sandwich.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), sandwich).ifSuccess(saved -> tag.put(KEY, saved));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(KEY, Tag.TAG_COMPOUND)) {
            Sandwich.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), tag.get(KEY)).ifSuccess(loaded -> sandwich = loaded);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        sandwich = input.getOrDefault(GTFood.SANDWICH, Sandwich.ordinary());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(GTFood.SANDWICH, sandwich.single());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level == null) return;
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }
}
