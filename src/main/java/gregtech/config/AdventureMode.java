package gregtech.config;

import gregtech.registry.OldItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;

/** The settings forceAdventureMode and AdventureModeStartingKit. */
final class AdventureMode {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final int PURPLE_DRINK = 1600;
    private static final int DRY_GRASS = 12_001;
    private static final List<Integer> SANDWICHES = List.of(7010, 7011, 7015, 7014);

    private AdventureMode() {}

    /** Puts a player who may build into adventure mode, with the starting kit if the settings want one. */
    static void enforce(Player player) {
        if (!(player instanceof ServerPlayer server) || !player.mayBuild() || player.isCreative() || player.isSpectator()) return;
        server.setGameMode(GameType.ADVENTURE);
        if (!GTConfig.Server.ADVENTURE_MODE_KIT.get()) return;
        player.sendSystemMessage(Component.literal("Thank you for choosing the GregTech-6 Adventure Mode Starter Kit."));
        for (ItemStack stack : kit(player.getRandom().nextInt(SANDWICHES.size()))) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    /**
     * What the original gave. Its drinks came in a crate, which this gives as its contents. Items that do not exist yet are left out.
     *
     * @param sandwich which of the four large sandwiches
     */
    static List<ItemStack> kit(int sandwich) {
        List<ItemStack> kit = new ArrayList<>();
        kit.add(old(BOTTLES, PURPLE_DRINK, 6));
        kit.add(new ItemStack(Items.GLASS_BOTTLE, 3));
        kit.add(old(FOOD, DRY_GRASS, 9));
        kit.add(new ItemStack(Items.STICK, 16));
        kit.add(new ItemStack(Items.FLINT, 12));
        kit.add(new ItemStack(Items.DIRT, 16));
        kit.add(new ItemStack(Items.OAK_SAPLING, 4));
        kit.add(old(FOOD, SANDWICHES.get(sandwich), 1));
        kit.removeIf(ItemStack::isEmpty);
        return kit;
    }

    private static ItemStack old(String name, int meta, int count) {
        return OldItems.find(name, meta).stream().findFirst().map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY);
    }
}
