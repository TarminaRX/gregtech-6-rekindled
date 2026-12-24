package gregtech;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.UUID;
import java.util.function.Consumer;

/** Players for server tests. */
public final class TestPlayers {
    private TestPlayers() {}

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
        return player;
    }

    /** A new survival player with nothing but an item in the main hand. */
    public static ServerPlayer holding(ServerLevel level, ItemStack stack) {
        return holding(level, stack, message -> {});
    }
}
