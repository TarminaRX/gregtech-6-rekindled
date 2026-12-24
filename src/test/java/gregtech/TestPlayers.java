package gregtech;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/** Players for server tests. */
public final class TestPlayers {
    private static final Queue<ServerPlayer> PRESENT = new ConcurrentLinkedQueue<>();

    private TestPlayers() {}

    /** Makes sure that a player leaves after the test. Needed for players that do not come from here. */
    public static <P extends ServerPlayer> P leavingLater(P player) {
        PRESENT.add(player);
        return player;
    }

    /** Lets all players leave. Otherwise they would go on turning a crank in the place that they clicked last. */
    public static void dismissAll() {
        for (ServerPlayer player = PRESENT.poll(); player != null; player = PRESENT.poll()) player.discard();
    }

    /** The same, but one that listens to what blocks and tools tell. */
    public static ServerPlayer holding(ServerLevel level, ItemStack stack, Consumer<String> messages) {
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "tester")) {
            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                messages.accept(message.getString());
            }
        };
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return leavingLater(player);
    }

    /** A new survival player with nothing but an item in the main hand. */
    public static ServerPlayer holding(ServerLevel level, ItemStack stack) {
        return holding(level, stack, message -> {});
    }
}
