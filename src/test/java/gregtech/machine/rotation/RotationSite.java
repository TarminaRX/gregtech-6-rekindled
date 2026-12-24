package gregtech.machine.rotation;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Builds axles, gearboxes and machines on a {@link TestSite}, the way a player does. */
record RotationSite(TestSite site, List<String> messages, List<ServerPlayer> players) {
    static void on(MinecraftServer server, Consumer<RotationSite> test) {
        TestSite.on(server, site -> {
            RotationSite builder = new RotationSite(site, new ArrayList<>(), new ArrayList<>());
            try {
                test.accept(builder);
            } finally {
                // Like players who leave. Otherwise they would go on turning the cranks of other tests.
                builder.players.forEach(Entity::discard);
            }
        });
    }

    BlockPos center() {
        return site.center();
    }

    /** Puts a machine there with its front in a direction. */
    <T extends BlockEntity> T machine(BlockPos pos, String id, Direction facing, Class<T> type) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id(id)).defaultBlockState();
        site.level.setBlockAndUpdate(pos, state.setValue(ConverterBlock.FACING, facing));
        return type.cast(site.level.getBlockEntity(pos));
    }

    GearboxBlockEntity gearbox(BlockPos pos, String material, Direction... gears) {
        site.level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(GregTech.id("gearbox/" + material)).defaultBlockState());
        GearboxBlockEntity gearbox = (GearboxBlockEntity) site.level.getBlockEntity(pos);
        for (Direction gear : gears) gearbox.process().changeGear(gear.ordinal());
        return gearbox;
    }

    /** A straight row with open ends. */
    AxleBlockEntity[] row(BlockPos start, Direction direction, int length, String axle) {
        AxleBlockEntity[] row = new AxleBlockEntity[length];
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("axle/" + axle)).defaultBlockState();
        state = ConnectorBlock.withConnection(ConnectorBlock.withConnection(state, direction, true), direction.getOpposite(), true);
        for (int i = 0; i < length; i++) {
            site.level.setBlockAndUpdate(start.relative(direction, i), state);
            row[i] = axle(start.relative(direction, i));
        }
        return row;
    }

    AxleBlockEntity axle(BlockPos pos) {
        return (AxleBlockEntity) site.level.getBlockEntity(pos);
    }

    boolean isConnected(BlockPos pos, Direction side) {
        return ConnectorBlock.isConnected(site.level.getBlockState(pos), side);
    }

    AxleRotation rotationAt(BlockPos pos) {
        return site.level.getBlockState(pos).getValue(AxleBlock.ROTATION);
    }

    ServerPlayer player(ItemStack held) {
        ServerPlayer player = TestPlayers.holding(site.level, held, messages::add);
        player.setPos(Vec3.atCenterOf(center().above(2)));
        players.add(player);
        return player;
    }

    /** Uses what somebody holds on the middle of a side. */
    static InteractionResult use(ServerPlayer player, BlockPos pos, Direction face) {
        Vec3 where = Vec3.atCenterOf(pos).relative(face, 0.5);
        UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(where, face, pos, false));
        InteractionResult first = player.getMainHandItem().onItemUseFirst(click);
        return first == InteractionResult.PASS ? player.getMainHandItem().useOn(click) : first;
    }

    /** Places a block of this mod by clicking on another one. */
    void build(String id, BlockPos against, Direction face) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id(id)));
        if (!use(player(stack), against, face).consumesAction()) throw new AssertionError("Cannot place " + id);
    }

    ServerPlayer holdingTool(MaterialToolItem tool) {
        return player(tool.create(ToolMaterials.of("Steel", "Steel")));
    }

    InteractionResult wrench(BlockPos pos, Direction side) {
        return use(holdingTool(GTTools.WRENCH.get()), pos, side);
    }

    InteractionResult monkeyWrench(BlockPos pos, Direction side) {
        return use(holdingTool(GTTools.MONKEY_WRENCH.get()), pos, side);
    }

    String inspect(BlockPos pos) {
        messages.clear();
        use(holdingTool(GTTools.MAGNIFYING_GLASS.get()), pos, Direction.UP);
        return messages.getFirst();
    }
}
