package gregtech;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.UUID;

/** Players for server tests. */
public final class TestPlayers {
    private TestPlayers() {}

    /** A new survival player with nothing but an item in the main hand. */
    public static ServerPlayer holding(ServerLevel level, ItemStack stack) {
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "tester"));
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player;
    }
}
