package gregtech.machine;

import gregtech.TestPlayers;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A machine named in an anvil keeps its name on its screen and when it is picked up again. */
@ExtendWith(EphemeralTestServerProvider.class)
class CustomNamesTest {
    @Test
    void aMachineKeepsItsName(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos ground = site.center().below();
            site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            Item ovenItem = BuiltInRegistries.ITEM.get(gregtech.GregTech.id("oven/steel"));
            ItemStack oven = new ItemStack(ovenItem);
            oven.set(DataComponents.CUSTOM_NAME, Component.literal("Kitchen"));
            ServerPlayer player = TestPlayers.holding(site.level, oven);
            player.gameMode.useItemOn(player, site.level, oven, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));

            BasicMachineBlockEntity placed = (BasicMachineBlockEntity) site.level.getBlockEntity(site.center());
            assertEquals("Kitchen", placed.getDisplayName().getString());

            ServerPlayer collector = TestPlayers.holding(site.level, GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel")));
            collector.gameMode.destroyBlock(site.center());
            ItemStack back = collector.getInventory().items.stream().filter(stack -> stack.is(ovenItem)).findFirst().orElseThrow();
            assertEquals("Kitchen", back.getHoverName().getString());
        });
    }
}
