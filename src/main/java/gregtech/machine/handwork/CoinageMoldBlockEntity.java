package gregtech.machine.handwork;

import gregtech.machine.AutomationAccess;
import gregtech.material.Material;
import gregtech.registry.GTHandwork;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** The tiny plate or the coin in a mold. */
public final class CoinageMoldBlockEntity extends HandworkBlockEntity {
    private static final String PLATE = "plateTiny";
    private static final String MATERIAL_TAG = "material";

    /** The original remembers this instead of asking the coin. */
    private Surface metal = Surface.NOTHING;
    private Surface surface = Surface.NOTHING;

    public CoinageMoldBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.COINAGE_MOLD_ENTITY.get(), pos, state, 1);
    }

    public Surface surface() {
        return surface;
    }

    private ItemStack content() {
        return slots().getStackInSlot(0);
    }

    private static Optional<Material> plateMaterial(ItemStack stack) {
        return MaterialItemLookup.contentsOf(stack).stream().filter(content -> content.form().name().equals(PLATE)).map(Content::material).findFirst();
    }

    void use(Hand hand) {
        if (!content().isEmpty()) {
            if (hand.take(content(), false)) slots().setStackInSlot(0, ItemStack.EMPTY);
            return;
        }
        ItemStack held = hand.held();
        if (plateMaterial(held).isEmpty()) return;
        ItemStack plate = held.copyWithCount(1);
        if (!hand.player().hasInfiniteMaterials()) held.shrink(1);
        slots().setStackInSlot(0, plate);
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 1);
    }

    /** @return whether there is a coin now */
    boolean strike() {
        Optional<Material> material = plateMaterial(content());
        if (material.isEmpty()) return false;
        ItemStack coin = Coinage.coinOf(material.get());
        if (coin.isEmpty()) return false;
        slots().setStackInSlot(0, coin.copyWithCount(1));
        return true;
    }

    @Override
    protected void contentsChanged() {
        Optional<Material> material = plateMaterial(content());
        if (content().isEmpty()) metal = Surface.NOTHING;
        else material.ifPresent(found -> metal = Surface.of(found));
        super.contentsChanged();
    }

    /** Plates go in, and only coins come out. */
    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(new SingleInput(slots(), 0), (slot, stack) -> plateMaterial(stack).isPresent(), slot -> plateMaterial(content()).isEmpty());
    }

    @Override
    protected void writeLook(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(metal.save(registries));
    }

    @Override
    protected void readLook(CompoundTag tag, HolderLookup.Provider registries) {
        surface = Surface.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(MATERIAL_TAG, metal.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        metal = Surface.load(tag.getCompound(MATERIAL_TAG), registries);
    }
}
