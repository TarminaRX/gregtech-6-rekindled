package gregtech.machine.button;

import gregtech.machine.RemoteControlled;
import gregtech.registry.GTSensors;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Whether an advanced button gives its signal, and for how long. */
public final class AdvancedButtonBlockEntity extends BlockEntity implements RemoteControlled {
    private static final String SETTINGS = "settings";
    private static final int TICKS_PER_SECOND = 20;
    private static final long SMALL_EFFORT = Hammerable.NORMAL_EFFORT / 100;
    private static final long HAMMER_EFFORT = Hammerable.NORMAL_EFFORT / 10;
    private static final float PITCH_ON = 1.5F;
    private static final float PITCH_OFF = 1.3F;

    private ButtonSettings settings = ButtonSettings.DEFAULT;
    private boolean isActive;
    private long ticksLeft;
    private boolean clicksWhenReleased;
    /** Only lamps look at what is around them, and only when that changes. */
    private boolean neighbourChanged = true;

    public AdvancedButtonBlockEntity(BlockPos pos, BlockState state) {
        super(GTSensors.BUTTON_ENTITY.get(), pos, state);
    }

    public ButtonSettings settings() {
        return settings;
    }

    int signal() {
        return isActive && !settings.isLamp() ? settings.strength() : 0;
    }

    void tick() {
        if (settings.isLamp()) {
            if (neighbourChanged) setActive(level.hasNeighborSignal(worldPosition));
        } else if (isActive != settings.isInverted() && !settings.isSwitch()) {
            setChanged();
            if (--ticksLeft < 0) {
                setActive(settings.isInverted());
                if (clicksWhenReleased) click();
            }
        }
        neighbourChanged = false;
    }

    void onNeighbourChanged() {
        neighbourChanged = true;
    }

    void press() {
        toggle();
        clicksWhenReleased = true;
        click();
    }

    /** Without any sound. */
    @Override
    public boolean activateRemotely() {
        if (settings.isLamp()) return true;
        toggle();
        clicksWhenReleased = false;
        return true;
    }

    private void toggle() {
        if (settings.isSwitch()) {
            setActive(!isActive);
        } else {
            ticksLeft = settings.length();
            setActive(!settings.isInverted());
        }
    }

    private void click() {
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, isActive ? PITCH_ON : PITCH_OFF);
    }

    private void setActive(boolean active) {
        isActive = active;
        setChanged();
        show();
        updateNeighbours();
    }

    /** Its look is part of its block state. */
    private void show() {
        BlockState state = getBlockState().setValue(AdvancedButtonBlock.DESIGN, settings.design()).setValue(AdvancedButtonBlock.LIT, isActive != settings.glowsUnpressed());
        if (state != getBlockState()) level.setBlock(worldPosition, state, AdvancedButtonBlock.UPDATE_CLIENTS);
    }

    private void updateNeighbours() {
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(worldPosition.relative(getBlockState().getValue(AdvancedButtonBlock.FACING).getOpposite()), getBlockState().getBlock());
    }

    // Tools

    long useTool(ToolProperties tool, UseOnContext context) {
        boolean isSneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        if (tool == ToolTypes.CHISEL) {
            ButtonDesign design = ButtonDesign.of(settings.design());
            change(settings.withDesign(isSneaking ? design.nextGroup() : design.next()));
            return SMALL_EFFORT;
        }
        if (tool == ToolTypes.SCREWDRIVER) {
            change(settings.longer(isSneaking ? TICKS_PER_SECOND : 1));
            tellLength(context);
            return SMALL_EFFORT;
        }
        if (tool == ToolTypes.WIRE_CUTTER) {
            change(isSneaking ? settings.weaker() : settings.stronger());
            tellStrength(context);
            updateNeighbours();
            return SMALL_EFFORT;
        }
        if (tool == ToolTypes.SOFT_HAMMER) {
            if (isSneaking) {
                change(settings.withOtherGlow());
                tellGlow(context);
            } else {
                settings = settings.inverted();
                setActive(!isActive);
                tellInverted(context);
            }
            return HAMMER_EFFORT;
        }
        if (tool == ToolTypes.MONKEY_WRENCH) {
            change(settings.nextMode(isSneaking));
            neighbourChanged = true;
            updateNeighbours();
            tellMode(context);
            return HAMMER_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        tellStrength(context);
        if (!settings.isSwitch()) tellLength(context);
        tellMode(context);
        tellInverted(context);
        tellGlow(context);
        return ToolTarget.LOOKING;
    }

    private void change(ButtonSettings newSettings) {
        settings = newSettings;
        setChanged();
        show();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), AdvancedButtonBlock.UPDATE_CLIENTS);
    }

    private static void tell(UseOnContext context, String key, Object... values) {
        ToolTarget.tell(context, "advanced_button." + key, values);
    }

    private void tellStrength(UseOnContext context) {
        tell(context, "strength", settings.strength());
    }

    private void tellLength(UseOnContext context) {
        tell(context, "length", settings.length());
    }

    private void tellMode(UseOnContext context) {
        tell(context, settings.isLamp() ? "lamp" : settings.isSwitch() ? "switch" : "button");
    }

    private void tellInverted(UseOnContext context) {
        tell(context, settings.isInverted() ? "emits_unpressed" : "emits_pressed");
    }

    private void tellGlow(UseOnContext context) {
        tell(context, settings.glowsUnpressed() ? "glows_unpressed" : "glows_pressed");
    }

    // Saving

    /** Clients have to know which ones they can press. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(SETTINGS, ButtonSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).getOrThrow());
        tag.putBoolean("active", isActive);
        tag.putLong("ticks_left", ticksLeft);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        settings = ButtonSettings.CODEC.parse(NbtOps.INSTANCE, tag.get(SETTINGS)).result().orElse(ButtonSettings.DEFAULT);
        isActive = tag.getBoolean("active");
        ticksLeft = tag.getLong("ticks_left");
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // Those without any settings stack with new ones.
        if (!settings.equals(ButtonSettings.DEFAULT)) components.set(GTSensors.BUTTON_SETTINGS, settings);
    }

    /** An item does not remember whether it was pressed. */
    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        settings = components.getOrDefault(GTSensors.BUTTON_SETTINGS, ButtonSettings.DEFAULT);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SETTINGS);
    }
}
