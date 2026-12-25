package gregtech.machine.tank.cell;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.fluid.FluidContainers;
import gregtech.machine.TestSite;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.recipe.CannerRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTCells;
import gregtech.registry.GTFluids;
import gregtech.registry.GTReactors;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Capsule cells in the hand, in the world and in a canning machine. */
@ExtendWith(EphemeralTestServerProvider.class)
class CellTest {
    private static final int TIN = 32607;
    private static final int ALUMINIUM = 32610;
    private static final int STAINLESS = 32611;
    private static final int ADAMANTIUM = 32618;

    private static ItemStack cell(int number) {
        return new ItemStack(GTCells.byId().get(number).get());
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static ItemStack full(int number, String fluid) {
        return FluidContainers.fill(cell(number), fluid(fluid, 1_000)).orElseThrow().container();
    }

    @Test
    void allFortyAreThere(MinecraftServer server) {
        assertEquals(40, GTCells.byId().size());
        assertEquals(40, GTCells.byMaterial().size());
        GTCells.byId().forEach((number, cell) -> {
            assertTrue(number >= 32600 && number < 32640);
            assertEquals(List.of(cell.asItem()), List.copyOf(OldItems.find(OldItems.MACHINES, number)));
            assertEquals(1_000, cell.get().capacity());
            assertEquals(0.5F, cell.get().defaultDestroyTime());
            assertEquals(64, cell.toStack().getMaxStackSize());
            assertTrue(cell.toStack().is(TagKey.create(Registries.ITEM, GregTech.id("capcellcon"))));
        });
    }

    @Test
    void theyRefuseWhatTheyCannotHold(MinecraftServer server) {
        assertTrue(accepts(TIN, "water"));
        assertTrue(accepts(TIN, "helium"), "All of them hold gas");
        assertTrue(!accepts(TIN, "lava") && accepts(ADAMANTIUM, "lava"));
        assertTrue(!accepts(ALUMINIUM, "sulfuricacid") && accepts(STAINLESS, "sulfuricacid"));
        assertTrue(!accepts(STAINLESS, "heliumplasma"));
        // The limit is the last temperature that is fine.
        GTCells.byId().values().forEach(cell -> GTFluids.own().forEach(own -> {
            FluidStack fluid = new FluidStack(own.get(), 1);
            if (cell.get().allows(fluid)) assertTrue(fluid.getFluidType().getTemperature(fluid) <= cell.get().maximumTemperature());
        }));
    }

    private static boolean accepts(int number, String fluid) {
        return FluidContainers.fill(cell(number), fluid(fluid, 1_000)).isPresent();
    }

    @Test
    void fullOnesStackAndEmptyOnesAreLikeNew(MinecraftServer server) {
        ItemStack water = full(TIN, "water");
        assertEquals(64, water.getMaxStackSize());
        assertTrue(ItemStack.isSameItemSameComponents(water, full(TIN, "water")));
        assertTrue(ItemStack.matches(cell(TIN), FluidContainers.drain(water, 1_000).orElseThrow()));
        assertEquals(0, cell(TIN).copyWithCount(2).getCapability(Capabilities.FluidHandler.ITEM).fill(fluid("water", 1_000), FluidAction.EXECUTE), "Only one at a time");
        assertTrue(FluidContainers.drain(water, 300).map(CellItem::fluidIn).orElseThrow().getAmount() == 700);
    }

    @Test
    void canningMachinesFillAndEmptyThem(MinecraftServer server) {
        MachineRecipe filling = CannerRecipes.CANNER.find(null, new MachineInputs(List.of(cell(TIN)), List.of(fluid("helium", 5_000)))).orElseThrow();
        assertTrue(ItemStack.matches(full(TIN, "helium"), filling.outputs().getFirst().item()));
        assertEquals(1_000, filling.fluidInputs().getFirst().getAmount());
        MachineRecipe emptying = CannerRecipes.CANNER.find(null, new MachineInputs(List.of(full(TIN, "helium")), List.of())).orElseThrow();
        assertTrue(ItemStack.matches(cell(TIN), emptying.outputs().getFirst().item()));
        assertTrue(FluidStack.matches(fluid("helium", 1_000), emptying.fluidOutputs().getFirst()));
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(cell(TIN)), List.of(fluid("lava", 5_000)))).isEmpty());
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(cell(TIN)), List.of(fluid("water", 999)))).isEmpty());
    }

    private static ItemStack click(TestSite site, BlockPos pos, ItemStack held, boolean sneaks) {
        ServerPlayer player = TestPlayers.holding(site.level, held);
        player.setShiftKeyDown(sneaks);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos.above()), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem();
    }

    @Test
    void itWorksAsABlock(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos ground = site.center().below();
            site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            assertEquals(1, click(site, ground, cell(TIN), false).getCount());
            assertTrue(site.level.getBlockState(site.center()).isAir(), "Only who sneaks puts it down");
            assertTrue(click(site, ground, full(TIN, "water"), true).isEmpty());
            CellBlockEntity cell = (CellBlockEntity) site.level.getBlockEntity(site.center());
            assertTrue(FluidStack.matches(fluid("water", 1_000), cell.fluid()));
            assertNull(site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP), "Pipes cannot reach it");

            assertTrue(click(site, site.center(), new ItemStack(Items.BUCKET), false).is(Items.WATER_BUCKET));
            assertTrue(cell.fluid().isEmpty());
            assertTrue(click(site, site.center(), new ItemStack(Items.LAVA_BUCKET), false).is(Items.LAVA_BUCKET), "Too hot for tin");
            assertTrue(click(site, site.center(), new ItemStack(Items.WATER_BUCKET), false).is(Items.BUCKET));
            assertTrue(click(site, site.center(), new ItemStack(Items.WATER_BUCKET), false).is(Items.WATER_BUCKET), "It is full");

            CompoundTag saved = cell.saveWithoutMetadata(server.registryAccess());
            CellBlockEntity loaded = new CellBlockEntity(site.center(), cell.getBlockState());
            loaded.loadWithComponents(saved, server.registryAccess());
            assertTrue(FluidStack.matches(cell.fluid(), loaded.fluid()));
            var dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(1, dropped.size());
            assertTrue(ItemStack.matches(full(TIN, "water"), dropped.getFirst().getItem()));

            click(site, ground, cell(TIN), true);
            assertTrue(ItemStack.matches(cell(TIN), site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true)).getFirst().getItem()));
            assertEquals(1_000, ((CellBlockEntity) place(site)).pourIn(fluid("water", 5_000)));
            assertEquals(1_000, ((CellBlockEntity) site.level.getBlockEntity(site.center())).plunge());
        });
    }

    private static Object place(TestSite site) {
        site.level.setBlockAndUpdate(site.center(), GTCells.byId().get(TIN).get().defaultBlockState());
        return site.level.getBlockEntity(site.center());
    }

    @Test
    void aTapFillsTheCellBelow(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos tap = site.center().above();
            CellBlockEntity cell = (CellBlockEntity) place(site);
            BarrelBlockEntity drum = site.place(tap.north(), "drum/bronze", BarrelBlockEntity.class);
            drum.fluidAccess(null).fill(fluid("water", 1_100), FluidAction.EXECUTE);
            site.place(tap, "tap/stainless", BlockEntity.class);
            for (int i = 1; i <= 5; i++) {
                click(site, tap, ItemStack.EMPTY, false);
                assertEquals(Math.min(1_000, 250 * i), cell.fluid().getAmount());
            }
            assertEquals(100, drum.fluidAccess(null).getFluidInTank(0).getAmount());
        });
    }

    /** Extruders and the like look items up by form and material. */
    @Test
    void theyAreAFormOfTheirMaterial(MinecraftServer server) {
        GTCells.byMaterial().forEach((material, cell) -> assertEquals(cell.asItem(), MaterialItemLookup.stack(CellItem.FORM, material, 1).getItem()));
    }

    @Test
    void theGeigerCounterCanBeCrafted(MinecraftServer server) {
        var recipe = server.getRecipeManager().byKey(GTReactors.EMPTY_GEIGER_COUNTER.getId()).orElseThrow();
        assertTrue(recipe.value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(cell(ALUMINIUM))));
    }
}
