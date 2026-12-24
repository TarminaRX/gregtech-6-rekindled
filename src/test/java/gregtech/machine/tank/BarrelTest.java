package gregtech.machine.tank;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.fluid.FluidContainers;
import gregtech.machine.TestSite;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class BarrelTest {
    @Test
    void capacitiesAndLimitsAreThoseOfTheOriginal(MinecraftServer server) {
        BarrelBlock bronze = block("drum/bronze");
        assertEquals(64_000, bronze.capacity());
        assertEquals((long) (1357 * 1.25), bronze.meltingPoint());
        assertEquals(new FluidLimits(true, false, false, false), bronze.limits());
        assertEquals(10_000_000_000L, block("drum/infinity").capacity());
        assertEquals(1_000_000_000L, block("drum/infinity").meltingPoint());
        assertEquals(340, block("barrel/wooden").meltingPoint());
        assertTrue(block("barrel/wooden").holdsOnlySimpleFluids());
        assertEquals(32_000, block("plastic_canister").capacity());
    }

    @Test
    void dangerousFluidsDoWhatTheyDidInTheOriginal(MinecraftServer server) {
        assertReaction("drum/bronze", "water", BarrelBlock.Reaction.NONE);
        assertReaction("drum/bronze", "helium", BarrelBlock.Reaction.NONE);
        assertReaction("drum/bronze", "lava", BarrelBlock.Reaction.NONE);
        assertReaction("drum/bronze", "molten.iron", BarrelBlock.Reaction.MELTDOWN);
        assertReaction("drum/bronze", "steam", BarrelBlock.Reaction.ESCAPE);
        assertReaction("drum/bronze", "sulfuricacid", BarrelBlock.Reaction.DISSOLVE);
        assertReaction("drum/stainless_steel", "sulfuricacid", BarrelBlock.Reaction.NONE);
        assertReaction("barrel/wooden", "water", BarrelBlock.Reaction.NONE);
        assertReaction("barrel/wooden", "helium", BarrelBlock.Reaction.ESCAPE);
        assertReaction("barrel/wooden", "lava", BarrelBlock.Reaction.MELTDOWN);
    }

    @Test
    void whatItCannotHoldHappensInTheWorld(MinecraftServer server) {
        TestSite.on(server, site -> {
            BarrelBlockEntity drum = place(site, "drum/bronze");
            assertEquals(1000, tank(site).fill(fluid("steam", 1000), FluidAction.EXECUTE), "It gets in at first");
            site.tick(1, drum);
            assertFalse(drum.contents().hasFluid());
            assertTrue(site.level.getBlockState(site.center()).is(drum.getBlockState().getBlock()));

            tank(site).fill(fluid("sulfuricacid", 1000), FluidAction.EXECUTE);
            site.tick(1, drum);
            assertTrue(site.level.getBlockState(site.center()).isAir());

            // Fire needs something to stand on.
            BlockPos beside = site.center().east();
            for (BlockPos ground : List.of(beside.below(), site.center().below())) site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            BarrelBlockEntity barrel = place(site, "barrel/wooden");
            tank(site).fill(fluid("lava", 1000), FluidAction.EXECUTE);
            site.tick(1, barrel);
            assertTrue(site.level.getBlockState(site.center()).is(Blocks.LAVA));
            assertTrue(site.level.getBlockState(beside).is(Blocks.FIRE));

            barrel = place(site, "barrel/wooden");
            tank(site).fill(fluid("lava", 999), FluidAction.EXECUTE);
            site.tick(1, barrel);
            assertTrue(site.level.getBlockState(site.center()).is(Blocks.FIRE), "Less than a bucket only leaves fire");
        });
    }

    /** Pipes and pumps of any mod use this. */
    @Test
    void automationCanUseEverySide(MinecraftServer server) {
        TestSite.on(server, site -> {
            place(site, "drum/bronze");
            for (Direction side : Direction.values()) {
                IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
                assertEquals(10_000, tank.fill(fluid("water", 10_000), FluidAction.EXECUTE));
            }
            assertEquals(4_000, tank(site).fill(fluid("water", 10_000), FluidAction.EXECUTE), "64 buckets fit in");
            assertEquals(0, tank(site).fill(fluid("lava", 1000), FluidAction.EXECUTE));
            assertEquals(64_000, tank(site).drain(100_000, FluidAction.EXECUTE).getAmount());
            assertTrue(tank(site).drain(1, FluidAction.EXECUTE).isEmpty());
        });
    }

    @Test
    void theLargestDrumHoldsMoreThanOneStack(MinecraftServer server) {
        TestSite.on(server, site -> {
            BarrelBlockEntity drum = place(site, "drum/infinity");
            FluidStack most = fluid("water", Integer.MAX_VALUE);
            for (int i = 0; i < 4; i++) assertEquals(Integer.MAX_VALUE, tank(site).fill(most, FluidAction.EXECUTE));
            assertEquals(10_000_000_000L - 4L * Integer.MAX_VALUE, tank(site).fill(most, FluidAction.EXECUTE));
            assertEquals(10_000_000_000L, drum.contents().amount());
            assertEquals(Integer.MAX_VALUE, tank(site).getFluidInTank(0).getAmount());
        });
    }

    @Test
    void keepsItsContentsAsAnItem(MinecraftServer server) {
        TestSite.on(server, site -> {
            place(site, "drum/bronze");
            tank(site).fill(fluid("honey", 1234), FluidAction.EXECUTE);
            ItemStack full = pickUp(site);
            assertEquals(1234, BarrelItem.contentsOf(full).amount());
            assertEquals(1, full.getMaxStackSize());

            BarrelBlockEntity placed = place(site, "drum/bronze");
            placed.applyComponentsFromItemStack(full);
            assertTrue(FluidStack.matches(fluid("honey", 1234), tank(site).getFluidInTank(0)));

            tank(site).drain(1234, FluidAction.EXECUTE);
            ItemStack empty = pickUp(site);
            assertFalse(empty.has(GTDataComponents.BARREL_CONTENTS));
            assertEquals(16, empty.getMaxStackSize());
            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(empty.getItem()), empty), "Empty ones stack");
        });
    }

    @Test
    void savesAndLoadsEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            BarrelBlockEntity barrel = place(site, "barrel/wooden");
            tank(site).fill(fluid("milk", 4000), FluidAction.EXECUTE);
            click(site, GTTools.WRENCH);
            click(site, GTTools.SOFT_HAMMER);
            site.tick(10, barrel);
            CompoundTag saved = barrel.saveWithoutMetadata(site.level.registryAccess());
            BarrelBlockEntity loaded = new BarrelBlockEntity(barrel.getBlockPos(), barrel.getBlockState());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(barrel.contents(), loaded.contents());
            assertTrue(loaded.contents().autoOutput() && loaded.contents().sealed());
            assertEquals(9, loaded.contents().sealedTicks());
        });
    }

    /** An item has no world to do damage in, so it refuses what the block would only lose. */
    @Test
    void theItemIsATankOfItsOwn(MinecraftServer server) {
        ItemStack drum = new ItemStack(block("drum/bronze"));
        assertTrue(FluidContainers.fill(drum, fluid("steam", 1000)).isEmpty());
        assertTrue(FluidContainers.fill(drum, fluid("sulfuricacid", 1000)).isEmpty());
        FluidContainers.Filled filled = FluidContainers.fill(drum, fluid("water", 100_000)).orElseThrow();
        assertEquals(64_000, filled.amount());
        assertFalse(drum.has(GTDataComponents.BARREL_CONTENTS), "The original stack stays as it was");
        assertEquals(64_000, FluidContainers.contentsOf(filled.container()).getAmount());
        ItemStack rest = FluidContainers.drain(filled.container(), 64_000).orElseThrow();
        assertTrue(ItemStack.matches(drum, rest));

        IFluidHandler several = drum.copyWithCount(2).getCapability(Capabilities.FluidHandler.ITEM);
        assertEquals(0, several.fill(fluid("water", 1000), FluidAction.EXECUTE), "This would double the water");
    }

    @Test
    void aWrenchMakesItFillWhatIsBelowOrAbove(MinecraftServer server) {
        TestSite.on(server, site -> {
            BarrelBlockEntity drum = place(site, "drum/bronze");
            BarrelBlockEntity above = site.place(site.center().above(), "drum/bronze", BarrelBlockEntity.class);
            BarrelBlockEntity below = site.place(site.center().below(), "drum/bronze", BarrelBlockEntity.class);
            tank(site).fill(fluid("water", 5000), FluidAction.EXECUTE);
            site.tick(1, drum);
            assertEquals(5000, drum.contents().amount());

            assertEquals(List.of("Will fill vertically adjacent Tanks (depending on Gravity and State of Matter)"), click(site, GTTools.MONKEY_WRENCH));
            site.tick(1, drum);
            assertEquals(0, drum.contents().amount());
            assertEquals(5000, below.contents().amount(), "Water flows down");

            tank(site).fill(fluid("helium", 5000), FluidAction.EXECUTE);
            site.tick(1, drum);
            assertEquals(5000, above.contents().amount(), "Gas finds a way in any direction");
            assertEquals(List.of("Won't fill vertically adjacent Tanks"), click(site, GTTools.WRENCH));
        });
    }

    /** 25 L of milk take 16 * 32 ticks. */
    @Test
    void sealedMilkSpoils(MinecraftServer server) {
        TestSite.on(server, site -> {
            BarrelBlockEntity barrel = place(site, "barrel/wooden");
            tank(site).fill(fluid("milk", 50), FluidAction.EXECUTE);
            site.tick(2000, barrel);
            assertTrue(tank(site).getFluidInTank(0).is(GTFluids.get("milk")), "Nothing happens in an open barrel");

            assertEquals(List.of("Sealed"), click(site, GTTools.SOFT_HAMMER));
            assertNull(tank(site), "Nothing gets in or out");
            site.tick(1 + 2 * 16 * 32, barrel);
            assertEquals("milk", GTFluids.definitionOf(barrel.contents().fluid().getFluid()).orElseThrow().name());
            assertEquals("Sealed (1,024 / 1,024)".replace(",", ""), click(site, GTTools.MAGNIFYING_GLASS).getLast());
            site.tick(1, barrel);
            assertEquals("spoiledmilk", GTFluids.definitionOf(barrel.contents().fluid().getFluid()).orElseThrow().name());
            assertEquals(50, barrel.contents().amount());
            assertEquals(List.of("Normal"), click(site, GTTools.SOFT_HAMMER));
            assertEquals(50, tank(site).drain(100, FluidAction.EXECUTE).getAmount());
        });
    }

    @Test
    void instrumentsReadIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            place(site, "drum/bronze");
            assertEquals(List.of("Won't fill vertically adjacent Tanks", "Capacity: 64,000 L"), click(site, GTTools.MAGNIFYING_GLASS));
            assertEquals(List.of("Temperature: 293K"), measure(site));
            tank(site).fill(fluid("lava", 2000), FluidAction.EXECUTE);
            assertEquals("2,000 L of Lava (Liquid); Max: 64,000 L", click(site, GTTools.MAGNIFYING_GLASS).getLast());
            assertEquals(List.of("Temperature: 1300K"), measure(site));
        });
    }

    private static List<String> measure(TestSite site) {
        return useOnTop(site, GTTools.THERMOMETER.toStack());
    }

    /** Uses a tool on the middle of the top and returns what it tells. */
    private static List<String> click(TestSite site, DeferredItem<? extends MaterialToolItem> tool) {
        return useOnTop(site, tool.get().create(ToolMaterials.of("Steel", "Wood")));
    }

    private static List<String> useOnTop(TestSite site, ItemStack tool) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = TestPlayers.holding(site.level, tool, messages::add);
        BlockPos pos = site.center();
        BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(0.5, 1, 0.5), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, tool, InteractionHand.MAIN_HAND, top);
        return messages;
    }

    private static ItemStack pickUp(TestSite site) {
        ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
        List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
        assertEquals(1, drops.size(), "No tool is needed");
        return drops.getFirst().getItem();
    }

    private static BarrelBlockEntity place(TestSite site, String barrel) {
        return site.place(site.center(), barrel, BarrelBlockEntity.class);
    }

    private static IFluidHandler tank(TestSite site) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP);
    }

    private static void assertReaction(String barrel, String fluid, BarrelBlock.Reaction expected) {
        assertEquals(expected, block(barrel).reactionTo(fluid(fluid, 1000)), fluid + " in " + barrel);
    }

    private static BarrelBlock block(String path) {
        return (BarrelBlock) BuiltInRegistries.BLOCK.get(GregTech.id(path));
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }
}
