package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.registry.GTReactors;
import gregtech.registry.GTSensors;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Measures for a {@link SensorProcess}, after everything else has ticked. See {@link SensorTicker}. */
public class SensorBlockEntity extends BlockEntity {
    private static final String SETTINGS = "settings";
    /** Smaller changes are only shown once a second. */
    private static final int NOTABLE_CHANGE = 50;
    private static final int TICKS_BETWEEN_UPDATES = 20;

    private final SensorProcess process = new SensorProcess();
    private int shownNumber;
    /** When it measured last, on the clock of the computer. */
    private long measuredAt = Util.getMillis();

    public SensorBlockEntity(BlockPos pos, BlockState state) {
        this(GTSensors.SENSOR_ENTITY.get(), pos, state);
    }

    protected SensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public final SensorType type() {
        return ((SensorBlock) getBlockState().getBlock()).type();
    }

    public SensorProcess process() {
        return process;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) startMeasuring(server);
    }

    /** Has to see to it that {@link #measure} is called. */
    protected void startMeasuring(ServerLevel server) {
        SensorTicker.add(server, this);
    }

    /** Called at the end of a tick. */
    public final void measure() {
        long now = Util.getMillis();
        Gauge reading = read(SensorTarget.of(this, now - measuredAt));
        measuredAt = now;
        boolean hasNewSignal = process.measure(reading.value(), reading.maximum());
        if (hasNewSignal) onSignalChanged();
        int change = Math.abs(process.displayed() - shownNumber);
        if (change >= NOTABLE_CHANGE || change > 0 && level.getGameTime() % TICKS_BETWEEN_UPDATES == 0) show();
        // What is measured is soon outdated, but the average of many values takes long.
        if (process.settings().values() > 1) setChanged();
    }

    protected Gauge read(SensorTarget target) {
        return type().read(target);
    }

    private void onSignalChanged() {
        setChanged();
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    /** Tells clients what is on the display. */
    private void show() {
        shownNumber = process.displayed();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void onSettingsChanged() {
        setChanged();
        show();
    }

    void press(int row, boolean isPlus) {
        if (!process.press(row, isPlus)) return;
        click();
        onSettingsChanged();
    }

    int changeAveraging(int row, boolean isPlus) {
        int values = process.changeAveraging(row, isPlus);
        click();
        onSettingsChanged();
        return values;
    }

    void toggleHexadecimal() {
        process.toggleHexadecimal();
        onSettingsChanged();
    }

    void nextMode() {
        if (process.nextMode()) onSignalChanged();
        onSettingsChanged();
    }

    void reset() {
        process.reset();
        onSignalChanged();
        onSettingsChanged();
    }

    private void click() {
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 1);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveSettings(tag);
        tag.putInt("displayed", process.displayed());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void saveSettings(CompoundTag tag) {
        tag.put(SETTINGS, SensorSettings.CODEC.encodeStart(NbtOps.INSTANCE, process.settings()).getOrThrow());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveSettings(tag);
        tag.putInt("displayed", process.displayed());
        tag.putInt("signal", process.signal());
        tag.putInt("index", process.index());
        tag.putIntArray("values", process.values());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(SensorSettings.CODEC.parse(NbtOps.INSTANCE, tag.get(SETTINGS)).result().orElse(SensorSettings.DEFAULT));
        process.loadReading(tag.getInt("displayed"), tag.getInt("signal"), tag.getInt("index"), tag.getIntArray("values"));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // Those without any settings stack with new ones.
        if (!process.settings().equals(SensorSettings.DEFAULT)) components.set(GTReactors.SENSOR_SETTINGS, process.settings());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        process.load(components.getOrDefault(GTReactors.SENSOR_SETTINGS, SensorSettings.DEFAULT));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SETTINGS);
    }
}
