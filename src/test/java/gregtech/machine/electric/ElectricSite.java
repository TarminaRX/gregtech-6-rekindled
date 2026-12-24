package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.wire.WireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Builds wires and electric machines on a {@link TestSite}, and lets time pass, which wires depend on. */
public record ElectricSite(TestSite site, List<String> messages) {
    public static void on(MinecraftServer server, Consumer<ElectricSite> test) {
        TestSite.on(server, site -> test.accept(new ElectricSite(site, new ArrayList<>())));
    }

    public BlockPos center() {
        return site.center();
    }

    /** Puts a wire there with some sides open, as if it had been there for at least one tick. */
    public WireBlockEntity wire(BlockPos pos, String id, Direction... connections) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id(id)).defaultBlockState();
        for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
        site.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return load(pos);
    }

    /** A straight row with open ends. */
    public WireBlockEntity[] row(BlockPos start, Direction direction, int length, String id) {
        WireBlockEntity[] row = new WireBlockEntity[length];
        for (int i = 0; i < length; i++) row[i] = wire(start.relative(direction, i), id, direction, direction.getOpposite());
        return row;
    }

    /** The game does this at the start of its next tick, which the test server does not have. */
    public WireBlockEntity load(BlockPos pos) {
        WireBlockEntity wire = (WireBlockEntity) site.level.getBlockEntity(pos);
        wire.onLoad();
        return wire;
    }

    /** Puts a machine there with its front in a direction. */
    public <T extends BlockEntity> T machine(BlockPos pos, String id, Direction facing, Class<T> type) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id(id)).defaultBlockState();
        site.level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.FACING, facing));
        return type.cast(site.level.getBlockEntity(pos));
    }

    /** Lets a tick pass, in which these machines take their turn. */
    public void tick(BlockEntity... machines) {
        ServerLevelData time = (ServerLevelData) site.level.getLevelData();
        time.setGameTime(time.getGameTime() + 1);
        site.tick(1, machines);
    }

    public BlockState state(BlockPos pos) {
        return site.level.getBlockState(pos);
    }

    public boolean isConnected(BlockPos pos, Direction side) {
        return ConnectorBlock.isConnected(state(pos), side);
    }

    public EnergyReceiver receiver(BlockPos pos, Direction side) {
        return site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos, side);
    }

    public long insert(BlockPos pos, Direction side, EnergyType type, long size, long packets) {
        EnergyReceiver receiver = receiver(pos, side);
        return receiver == null ? 0 : receiver.insert(type, size, packets, false);
    }

    public ServerPlayer player(ItemStack held) {
        return TestPlayers.holding(site.level, held, messages::add);
    }

    /** Uses what somebody holds on a block. */
    public static InteractionResult use(ServerPlayer player, BlockPos pos, Direction face, Vec3 where) {
        UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(pos).add(where), face, pos, false));
        InteractionResult first = player.getMainHandItem().onItemUseFirst(click);
        return first == InteractionResult.PASS ? player.getMainHandItem().useOn(click) : first;
    }

    /** Uses a tool on the middle of a side. */
    public InteractionResult use(MaterialToolItem tool, BlockPos pos, Direction side) {
        messages.clear();
        return use(player(tool.create(ToolMaterials.of("Steel", "Steel"))), pos, side, middleOf(side));
    }

    /** Places a block by clicking on the middle of a side of another one. */
    public void build(String id, BlockPos against, Direction side) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id(id)));
        if (!use(player(stack), against, side, middleOf(side)).consumesAction()) throw new AssertionError("Cannot place " + id);
    }

    private static Vec3 middleOf(Direction side) {
        return new Vec3(0.5, 0.5, 0.5).relative(side, 0.5);
    }
}
