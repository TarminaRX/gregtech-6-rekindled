package gregtech;

import gregtech.block.OreBlockTypes;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.anvil.AnvilBlockEntity;
import gregtech.block.anvil.AnvilType;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays the first production chain from start to end, passing on the real result of each step. */
@ExtendWith(EphemeralTestServerProvider.class)
class OreToIngotTest {
    private static final Material COPPER = MaterialCatalog.get().material("Copper");
    private static final Material BRONZE = MaterialCatalog.get().material("Bronze");

    @Test
    void copperOreBecomesACopperIngot(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack hammer = GTTools.HARD_HAMMER.get()
                    .create(new ToolMaterials(BRONZE, MaterialCatalog.get().material("Wood")));
            ServerPlayer player = TestPlayers.holding(site.level, hammer);

            ItemStack crushed = mineOre(site, player);
            assertTrue(ItemStack.matches(copper("crushed"), crushed), crushed.toString());

            ItemStack dust = hammerOnAnvil(site, player, crushed);
            assertTrue(ItemStack.matches(copper("dust"), dust), dust.toString());

            ItemStack ingot = smelt(site, dust);
            assertTrue(ItemStack.matches(copper("ingot"), ingot), ingot.toString());
        });
    }

    /** A hammer gets one piece out of raw ore, and a crusher gets two. */
    @Test
    void aCrusherDoublesTheIngots(MinecraftServer server) {
        TestSite.on(server, site -> {
            int ingots = 0;
            for (ItemStack crushed : crush(site, copper("oreRaw"))) {
                ServerPlayer player = TestPlayers.holding(site.level, GTTools.HARD_HAMMER.get()
                        .create(new ToolMaterials(BRONZE, MaterialCatalog.get().material("Wood"))));
                assertTrue(ItemStack.matches(copper("crushed"), crushed), crushed.toString());
                ItemStack ingot = smelt(site, hammerOnAnvil(site, player, crushed));
                assertTrue(ItemStack.matches(copper("ingot"), ingot), ingot.toString());
                ingots++;
            }
            assertEquals(2, ingots);
        });
    }

    /** Strokes in both directions, as an engine makes them, until everything has come out below. */
    private static List<ItemStack> crush(TestSite site, ItemStack ore) {
        BasicMachineBlockEntity crusher = site.place(site.center(), "crusher/bronze", BasicMachineBlockEntity.class);
        crusher.inventory().setStackInSlot(0, ore);
        List<ItemEntity> output = site.itemsDroppedBy(() -> {
            for (int stroke = 0; stroke < 300; stroke++) {
                site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.SOUTH)
                        .insert(EnergyType.PISTON, stroke % 2 == 0 ? 32 : -32, 1, false);
                site.tick(1, crusher);
            }
        });
        return output.stream().map(ItemEntity::getItem).toList();
    }

    private static ItemStack mineOre(TestSite site, ServerPlayer player) {
        BlockPos pos = site.center();
        BlockState ore = GTOreBlocks.all().get(OreBlockTypes.all().getFirst()).get(COPPER).get().defaultBlockState();
        site.level.setBlockAndUpdate(pos, ore);
        List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(pos));
        assertEquals(1, drops.size());
        return drops.getFirst().getItem();
    }

    private static ItemStack hammerOnAnvil(TestSite site, ServerPlayer player, ItemStack crushed) {
        BlockPos pos = site.center();
        AnvilType bronze = AnvilType.ALL.stream()
                .filter(type -> type.materialName().equals(BRONZE.name())).findAny().orElseThrow();
        site.level.setBlockAndUpdate(pos,
                GTAnvils.byType().get(bronze).get().defaultBlockState().setValue(AnvilBlock.FACING, Direction.SOUTH));
        ((AnvilBlockEntity) site.level.getBlockEntity(pos)).setItem(0, crushed);

        BlockHitResult top = new BlockHitResult(
                Vec3.atLowerCornerOf(pos).add(0.25, 0.75, 0.5), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        return player.getInventory().items.stream()
                .filter(stack -> ItemStack.isSameItem(stack, copper("dust"))).findAny().orElse(ItemStack.EMPTY);
    }

    private static ItemStack smelt(TestSite site, ItemStack dust) {
        BlockPos pos = site.center();
        SolidBurningBoxBlockEntity box =
                site.place(pos, "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
        BasicMachineBlockEntity oven = site.place(pos.above(), "oven/steel", BasicMachineBlockEntity.class);
        box.inventory().setStackInSlot(0, new ItemStack(Items.COAL));
        oven.inventory().setStackInSlot(0, dust.copy());

        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));

        // Finished items leave through the right side of the oven.
        List<ItemEntity> output = site.itemsDroppedBy(() -> site.tick(40, box, oven));
        return output.isEmpty() ? oven.inventory().getStackInSlot(1) : output.getFirst().getItem();
    }

    private static ItemStack copper(String form) {
        return MaterialItemLookup.stack(form, COPPER, 1);
    }
}
