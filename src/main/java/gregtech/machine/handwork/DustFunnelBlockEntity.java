package gregtech.machine.handwork;

import gregtech.machine.AutomationAccess;
import gregtech.machine.ItemMover;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.recipe.DustAmounts;
import gregtech.registry.GTHandwork;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Dust that waits in a funnel, some of it loose. Until all of that has left, no other dust gets in. */
public final class DustFunnelBlockEntity extends HandworkBlockEntity {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;
    private static final int TICKS_BETWEEN_LOOKS = 100;
    private static final String MATERIAL_TAG = "material";
    private static final String AMOUNT_TAG = "amount";

    /** What the loose dust is made of. Null if there is none. */
    private @Nullable Material material;
    private long amount;
    /** Something in here or next to it has changed, so it is worth moving things before the usual time. */
    private boolean hasChanged;
    private Surface surface = Surface.NOTHING;

    public DustFunnelBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.DUST_FUNNEL_ENTITY.get(), pos, state, 2);
    }

    @Nullable Material material() {
        return material;
    }

    long amount() {
        return amount;
    }

    public Surface surface() {
        return surface;
    }

    void lookAround() {
        hasChanged = true;
    }

    @Override
    protected void contentsChanged() {
        hasChanged = true;
        super.contentsChanged();
    }

    private void setRest(@Nullable Material newMaterial, long newAmount) {
        material = newAmount > 0 ? newMaterial : null;
        amount = material == null ? 0 : newAmount;
        contentsChanged();
    }

    private int size() {
        return getBlockState().getValue(DustFunnelBlock.SIZE);
    }

    private ItemStack piece(Material of) {
        return MaterialItemLookup.stack(DustFunnelBlock.sizes().get(size()).name(), of, 1);
    }

    void pourIn(Hand hand) {
        ItemStack held = hand.held();
        if (!mayInsert(Direction.UP, INPUT, held)) return;
        slots().setStackInSlot(INPUT, held.copyAndClear());
    }

    void tick() {
        boolean isTime = hasChanged || level.getGameTime() % TICKS_BETWEEN_LOOKS == 0;
        hasChanged = false;
        if (isTime && slots().getStackInSlot(INPUT).isEmpty()) ItemMover.pull(level, worldPosition, Direction.UP, automationAccess(Direction.UP));
        // Without a change nothing in here can go any further.
        if (!isTime && !hasChanged) return;
        crush();
        portion();
        if (!slots().getStackInSlot(OUTPUT).isEmpty()) ItemMover.push(level, worldPosition, Direction.DOWN, automationAccess(Direction.DOWN));
    }

    /** Takes in as many pieces as it needs for the next portion. */
    private void crush() {
        ItemStack input = slots().getStackInSlot(INPUT);
        long needed = DustFunnelBlock.sizes().get(size()).amount() - amount;
        if (input.isEmpty() || needed <= 0) return;
        Optional<Content> dust = dustIn(input);
        if (dust.isEmpty()) return;
        long perPiece = dust.get().form().amount();
        int count = (int) Math.min(input.getCount(), Math.ceilDiv(needed, perPiece));
        slots().extractItem(INPUT, count, false);
        setRest(dust.get().material(), amount + count * perPiece);
    }

    private void portion() {
        long portion = DustFunnelBlock.sizes().get(size()).amount();
        if (material == null || amount < portion || !slots().getStackInSlot(OUTPUT).isEmpty()) return;
        ItemStack piece = piece(material);
        if (piece.isEmpty()) return;
        setRest(material, amount - portion);
        slots().setStackInSlot(OUTPUT, piece);
    }

    /** Which dust a stack is, or empty if it is none, or of something else than what is in here. */
    private Optional<Content> dustIn(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).filter(content -> content.form().hasTag(MaterialTags.DUST_BASED_FORM)
                && (material == null || content.material().equals(material)));
    }

    private boolean mayInsert(@Nullable Direction side, int slot, ItemStack stack) {
        return slot == INPUT && side != Direction.DOWN && slots().getStackInSlot(INPUT).isEmpty()
                && dustIn(stack).filter(content -> !piece(content.material()).isEmpty()).isPresent();
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(slots(), (slot, stack) -> mayInsert(side, slot, stack), slot -> slot == OUTPUT);
    }

    /** Only the loose dust, not what is still or already in one piece. Less than the smallest pile is lost. */
    void dropRest() {
        if (material == null) return;
        ItemStack rest = DustAmounts.dust(material, amount);
        setRest(null, 0);
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), rest);
    }

    @Override
    protected void dropContents() {
        dropRest();
        super.dropContents();
    }

    @Override
    protected void writeLook(CompoundTag tag, HolderLookup.Provider registries) {
        if (material != null) tag.merge(Surface.of(material).save(registries));
    }

    @Override
    protected void readLook(CompoundTag tag, HolderLookup.Provider registries) {
        surface = Surface.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (material == null) return;
        tag.putString(MATERIAL_TAG, material.name());
        tag.putLong(AMOUNT_TAG, amount);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        material = tag.contains(MATERIAL_TAG) ? MaterialCatalog.get().material(tag.getString(MATERIAL_TAG)) : null;
        amount = material == null ? 0 : tag.getLong(AMOUNT_TAG);
    }
}
