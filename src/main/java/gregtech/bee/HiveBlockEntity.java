package gregtech.bee;

import gregtech.registry.GTBees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The colour of a hive and who lives in it. Clients only know the colour. */
public final class HiveBlockEntity extends BlockEntity {
    /** What a hive looks like that nobody has lived in yet. */
    public static final int WHITE = 0xFFFFFF;
    private static final String COLOR = "color";
    private static final String CONTENTS = "contents";

    private int color = WHITE;
    private List<ItemStack> contents = List.of();
    private boolean isHarvested;

    public HiveBlockEntity(BlockPos pos, BlockState state) {
        super(GTBees.HIVE_ENTITY.get(), pos, state);
    }

    public void settle(int color, List<ItemStack> contents) {
        this.color = color;
        this.contents = contents.stream().map(ItemStack::copy).toList();
        setChanged();
    }

    public int color() {
        return color;
    }

    public List<ItemStack> contents() {
        return contents;
    }

    /** Only a player gets what is inside, no matter with what tool. */
    void harvest() {
        isHarvested = true;
    }

    void dropContents() {
        if (isHarvested) contents.forEach(stack -> Block.popResource(level, worldPosition, stack.copy()));
        contents = List.of();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (color != WHITE) components.set(GTBees.HIVE_COLOR, color);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        color = components.getOrDefault(GTBees.HIVE_COLOR, WHITE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(COLOR);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(COLOR, color);
        ListTag stacks = new ListTag();
        contents.forEach(stack -> stacks.add(stack.save(registries)));
        if (!stacks.isEmpty()) tag.put(CONTENTS, stacks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        color = tag.contains(COLOR) ? tag.getInt(COLOR) : WHITE;
        contents = tag.getList(CONTENTS, Tag.TAG_COMPOUND).stream()
                .map(stack -> ItemStack.parseOptional(registries, (CompoundTag) stack)).filter(stack -> !stack.isEmpty()).toList();
    }

    // Clients

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(COLOR, color);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The colour is part of the chunk's picture, which has to be drawn again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}
