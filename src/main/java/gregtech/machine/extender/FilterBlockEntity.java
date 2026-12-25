package gregtech.machine.extender;

import gregtech.machine.CustomNames;
import gregtech.logistics.SemiFiltered;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * An extender that only lets some things through. Its front lets everything pass.
 *
 * @param <S> the settings, which stay on the item
 */
public abstract class FilterBlockEntity<S> extends ExtenderBlockEntity implements SemiFiltered, MenuProvider {
    private static final String SETTINGS_TAG = "filter";
    private static final long SCREWDRIVER_EFFORT = 2_000;

    private final Supplier<DataComponentType<S>> component;
    private final S empty;
    private S settings;

    protected FilterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Supplier<DataComponentType<S>> component, S empty) {
        super(type, pos, state);
        this.component = component;
        this.empty = empty;
        this.settings = empty;
    }

    abstract boolean isInverted(S settings);

    abstract S inverted(S settings);

    abstract boolean allows(ItemStack stack);

    abstract boolean allows(FluidStack fluid);

    public final S settings() {
        return settings;
    }

    final void setSettings(S newSettings) {
        settings = newSettings;
        setChanged();
    }

    public final boolean isInverted() {
        return isInverted(settings);
    }

    @Override
    final boolean lets(@Nullable Direction side, ItemStack stack) {
        return !stack.isEmpty() && (isFront(side) || allows(stack));
    }

    @Override
    final boolean lets(@Nullable Direction side, FluidStack fluid) {
        return isFront(side) || allows(fluid);
    }

    private boolean isFront(@Nullable Direction side) {
        return side == getBlockState().getValue(ExtenderBlock.FACING);
    }

    final long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SCREWDRIVER) {
            setSettings(inverted(settings));
            tellMode(context);
            return SCREWDRIVER_EFFORT;
        }
        if (tool == ToolTypes.SOFT_HAMMER) {
            setSettings(empty);
            ToolTarget.tell(context, "extender.cleared");
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        tellMode(context);
        return ToolTarget.LOOKING;
    }

    private void tellMode(UseOnContext context) {
        ToolTarget.tell(context, isInverted() ? "extender.blacklist" : "extender.whitelist");
    }

    @Override
    public final Component getDisplayName() {
        return CustomNames.of(this, getBlockState().getBlock().getName());
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(SETTINGS_TAG, component.get().codecOrThrow().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), settings).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        settings = component.get().codecOrThrow().parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(SETTINGS_TAG)).result().orElse(empty);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!settings.equals(empty)) components.set(component.get(), settings);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        settings = components.getOrDefault(component.get(), empty);
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SETTINGS_TAG);
    }
}
