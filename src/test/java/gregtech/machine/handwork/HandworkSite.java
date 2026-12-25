package gregtech.machine.handwork;

import com.mojang.authlib.GameProfile;
import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** One block for work by hand, and somebody who works at it. */
record HandworkSite(TestSite site, ServerPlayer player, List<String> messages) {
    static final double MIDDLE = 8;
    /** On the rim of a bowl, but far from the symbol in the corner. */
    static final double RIM = 1;

    static void with(MinecraftServer server, String block, Consumer<HandworkSite> test) {
        TestSite.on(server, site -> {
            long time = site.level.getGameTime();
            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.leavingLater(new RealPlayer(site.level, messages));
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(Vec3.atCenterOf(site.center().east(2)));
            site.level.setBlockAndUpdate(site.center(), BuiltInRegistries.BLOCK.get(GregTech.id(block)).defaultBlockState());
            try {
                test.accept(new HandworkSite(site, player, messages));
            } finally {
                setTime(site.level, time);
            }
        });
    }

    /** Blocks ignore fake players, so this one claims to be real. */
    private static final class RealPlayer extends FakePlayer {
        private static final String PREFIX = "message.gregtech.";
        private final List<String> messages;

        private RealPlayer(ServerLevel level, List<String> messages) {
            super(level, new GameProfile(UUID.randomUUID(), "tester"));
            this.messages = messages;
        }

        @Override
        public boolean isFakePlayer() {
            return false;
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            // The generated names are not there on a test server.
            boolean isOwn = message.getContents() instanceof TranslatableContents contents && contents.getKey().startsWith(PREFIX);
            messages.add(isOwn ? textOf((TranslatableContents) message.getContents()) : message.getString());
        }
    }

    private static String textOf(TranslatableContents contents) {
        return Stream.concat(Stream.of(contents.getKey().substring(RealPlayer.PREFIX.length())),
                Stream.of(contents.getArgs()).map(value -> value instanceof Component part ? part.getString() : value.toString())).collect(Collectors.joining(" "));
    }

    ServerLevel level() {
        return site.level;
    }

    BlockPos pos() {
        return site.center();
    }

    <T extends BlockEntity> T entity(Class<T> type) {
        return type.cast(level().getBlockEntity(pos()));
    }

    /** The clock of the test world stands still. */
    static void setTime(ServerLevel level, long time) {
        ((ServerLevelData) level.getLevelData()).setGameTime(time);
    }

    void pass(int ticks) {
        for (int i = 0; i < ticks; i++) {
            setTime(level(), level().getGameTime() + 1);
            site.tick(1, level().getBlockEntity(pos()));
        }
    }

    HandworkSite hold(ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return this;
    }

    ItemStack held() {
        return player.getMainHandItem();
    }

    /** Clicks the top, with both places in sixteenths of a block. */
    InteractionResult clickTop(double x, double z) {
        return click(player, Direction.UP, x, z);
    }

    InteractionResult clickSide(Direction side) {
        return click(player, side, MIDDLE, MIDDLE);
    }

    InteractionResult click(ServerPlayer who, Direction side, double x, double z) {
        BlockHitResult hit = new BlockHitResult(new Vec3(x / 16, 0.5, z / 16).add(Vec3.atLowerCornerOf(pos())), side, pos(), false);
        return who.gameMode.useItemOn(who, level(), who.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    float exhaustion() {
        return player.getFoodData().getExhaustionLevel();
    }

    int carried(Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    IItemHandler items(Direction side) {
        return level().getCapability(Capabilities.ItemHandler.BLOCK, pos(), side);
    }

    IFluidHandler fluids(Direction side) {
        return level().getCapability(Capabilities.FluidHandler.BLOCK, pos(), side);
    }

    /** What is left of a block after the world was saved and loaded. */
    <T extends BlockEntity> T saveAndLoad(Class<T> type) {
        BlockEntity old = level().getBlockEntity(pos());
        return type.cast(BlockEntity.loadStatic(pos(), level().getBlockState(pos()), old.saveWithFullMetadata(level().registryAccess()), level().registryAccess()));
    }

    static ItemStack stack(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        if (stack.isEmpty()) throw new IllegalArgumentException("There is no " + form + " of " + material);
        return stack;
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Steel"));
    }
}
