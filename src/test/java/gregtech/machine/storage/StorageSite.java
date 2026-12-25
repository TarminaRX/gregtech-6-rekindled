package gregtech.machine.storage;

import com.mojang.authlib.GameProfile;
import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

/** A {@link TestSite} with players that open screens, click and hear messages. */
public record StorageSite(TestSite site, List<String> messages) {
    public static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    public static void on(MinecraftServer server, Consumer<StorageSite> test) {
        TestSite.on(server, site -> test.accept(new StorageSite(site, new ArrayList<>())));
    }

    public BlockPos center() {
        return site.center();
    }

    public <T extends BlockEntity> T place(BlockPos pos, String block, Class<T> type) {
        return site.place(pos, block, type);
    }

    public static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow(() -> new AssertionError(path)));
    }

    public static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    /** A new survival player next to the middle, who really gets to see the menus that open. */
    public ServerPlayer player(ItemStack held) {
        ServerPlayer player = new FakePlayer(site.level, new GameProfile(UUID.randomUUID(), "visitor")) {
            @Override
            public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> data) {
                closeMenu();
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }

            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                messages.add(message.getString());
            }

            private void closeMenu() {
                if (containerMenu != inventoryMenu) containerMenu.removed(this);
                containerMenu = inventoryMenu;
            }
        };
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(center().offset(0, 0, -2)));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return TestPlayers.leavingLater(player);
    }

    public ServerPlayer player() {
        return player(ItemStack.EMPTY);
    }

    public static boolean hasMenu(ServerPlayer player) {
        return player.containerMenu != player.inventoryMenu;
    }

    public static void close(ServerPlayer player) {
        player.containerMenu.removed(player);
        player.containerMenu = player.inventoryMenu;
    }

    public InteractionResult click(ServerPlayer player, BlockPos pos, Direction face, Vec3 where) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(where), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    public InteractionResult click(ServerPlayer player, Direction face) {
        return click(player, center(), face, MIDDLE);
    }

    public IItemHandler items(BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
    }

    /** Saves a block entity and reads it again into a new one. */
    public <T extends BlockEntity> T reload(T block) {
        var tag = block.saveWithFullMetadata(site.level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(block.getBlockPos(), block.getBlockState(), tag, site.level.registryAccess());
        site.level.setBlockEntity(loaded);
        @SuppressWarnings("unchecked")
        T same = (T) loaded;
        return same;
    }
}
