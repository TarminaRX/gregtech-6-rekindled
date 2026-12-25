package gregtech.machine.handwork;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static gregtech.machine.handwork.HandworkSite.MIDDLE;
import static gregtech.machine.handwork.HandworkSite.fluid;
import static gregtech.machine.handwork.HandworkSite.stack;
import static gregtech.machine.handwork.HandworkSite.tool;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Juicer, grindstone, sifting table, dust funnel and the mold for coins. */
@ExtendWith(EphemeralTestServerProvider.class)
class HandworkTest {
    private static final long UNIT = MaterialUnits.UNIT;

    // Juicer

    @Test
    void aJuicerSqueezesOneAtATime(MinecraftServer server) {
        HandworkSite.with(server, "juicer", site -> {
            site.hold(new ItemStack(Items.POTATO, 2)).clickTop(MIDDLE, 3);
            assertEquals(1, site.held().getCount());
            // Up to four pieces, each with a chance of 80%.
            assertTrue(site.carried(stack("dustSmall", "Potato", 1).getItem()) <= 4);
            assertEquals(256 / 10_000F, site.exhaustion(), 1e-6);
            site.clickSide(Direction.NORTH);
            assertTrue(site.held().isEmpty() || !site.held().is(Items.POTATO));
            assertTrue(FluidStack.matches(fluid("potatojuice", 150), site.fluids(Direction.DOWN).drain(1000, FluidAction.SIMULATE)));
            assertEquals(0, site.fluids(Direction.UP).fill(fluid("potatojuice", 10), FluidAction.EXECUTE), "Nothing can be poured in");
            assertNull(site.items(Direction.UP));

            site.hold(new ItemStack(Items.WHEAT_SEEDS)).clickTop(MIDDLE, 3);
            assertEquals(1, site.held().getCount(), "Another juice has to wait");
            site.hold(new ItemStack(Items.POTATO)).clickTop(2.5, 2.5);
            assertEquals(1, site.held().getCount(), "There is the symbol for the recipe viewer");
            assertEquals(150, site.saveAndLoad(JuicerBlockEntity.class).tanks().outputs().getFirst().getAmount());

            site.hold(GTTools.MAGNIFYING_GLASS.toStack()).clickTop(MIDDLE, 3);
            assertTrue(site.messages().getFirst().startsWith("150"), site.messages().toString());
            site.hold(tool(GTTools.PLUNGER.get())).clickTop(MIDDLE, 3);
            assertTrue(site.entity(JuicerBlockEntity.class).tanks().visible().isEmpty());
        });
    }

    @Test
    void aJuicerStopsAtABucketAndFillsIt(MinecraftServer server) {
        HandworkSite.with(server, "juicer", site -> {
            site.hold(new ItemStack(Items.SNOWBALL, 10));
            for (int i = 0; i < 10; i++) site.clickTop(MIDDLE, 3);
            assertEquals(6, site.held().getCount());
            HandTanks tanks = site.entity(JuicerBlockEntity.class).tanks();
            assertEquals(1000, tanks.outputs().getFirst().getAmount());
            ServerPlayer machine = TestPlayers.holding(site.level(), new ItemStack(Items.SNOWBALL));
            tanks.plunge();
            site.click(machine, Direction.UP, MIDDLE, 3);
            assertEquals(1, machine.getMainHandItem().getCount());
        });
    }

    // Grindstone

    private static int stone(HandworkSite site) {
        return site.level().getBlockState(site.pos()).getValue(GrindstoneBlock.STONE);
    }

    @Test
    void aGrindstoneNeedsAStoneAndTenClicks(MinecraftServer server) {
        HandworkSite.with(server, "grindstone", site -> {
            site.hold(new ItemStack(Items.FLINT, 3));
            for (int i = 0; i < 20; i++) site.clickTop(MIDDLE, MIDDLE);
            assertEquals(3, site.held().getCount());
            site.hold(new ItemStack(Items.SANDSTONE, 2)).clickTop(MIDDLE, MIDDLE);
            assertEquals(1, site.held().getCount());
            assertEquals(4, stone(site));

            Item arrow = stack("toolHeadArrow", "Flint", 1).getItem();
            site.hold(new ItemStack(Items.FLINT, 5));
            for (int i = 0; i < 9; i++) site.clickTop(MIDDLE, MIDDLE);
            assertEquals(0, site.carried(arrow));
            site.clickSide(Direction.NORTH); // The front counts as well.
            assertEquals(8, site.carried(arrow));
            assertEquals(1, site.carried(stack("dustTiny", "Flint", 1).getItem()));
            assertEquals(3, stone(site));
            assertEquals(1024 / 10_000F, site.exhaustion(), 1e-5);
            for (int i = 0; i < 40; i++) site.clickTop(MIDDLE, MIDDLE);
            assertEquals(0, stone(site));
            assertEquals(1, site.held().getCount(), "The stone was used up");
        });
    }

    @Test
    void aGrindstoneCannotBeUsedFromTheSideOrInTheCorner(MinecraftServer server) {
        HandworkSite.with(server, "grindstone", site -> {
            site.hold(new ItemStack(Items.RED_SANDSTONE, 9));
            for (Direction side : List.of(Direction.EAST, Direction.WEST, Direction.SOUTH)) assertFalse(site.clickSide(side) == InteractionResult.CONSUME && stone(site) > 0);
            site.level().setBlockAndUpdate(site.pos().east(), Blocks.AIR.defaultBlockState());
            site.level().setBlockAndUpdate(site.pos().west(), Blocks.AIR.defaultBlockState());
            site.level().setBlockAndUpdate(site.pos().south(), Blocks.AIR.defaultBlockState());
            int before = site.held().getCount();
            site.clickTop(5, 3); // It faces north, so the symbol is long in this direction.
            assertEquals(0, stone(site));
            site.clickTop(5, 5);
            assertEquals(8, stone(site));
            assertEquals(before - 1, site.held().getCount());
        });
    }

    @Test
    void aGrindstoneTurnsEnchantmentsIntoExperience(MinecraftServer server) {
        HandworkSite.with(server, "grindstone", site -> {
            site.level().setBlockAndUpdate(site.pos(), site.level().getBlockState(site.pos()).setValue(GrindstoneBlock.STONE, 4));
            var sharpness = site.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(sharpness, 3);
            List<ExperienceOrb> orbs = new ArrayList<>();
            Consumer<EntityJoinLevelEvent> listener = event -> { if (event.getEntity() instanceof ExperienceOrb orb) orbs.add(orb); };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityJoinLevelEvent.class, listener);
            site.hold(sword);
            for (int i = 0; i < 10; i++) site.clickTop(MIDDLE, MIDDLE);
            NeoForge.EVENT_BUS.unregister(listener);
            assertEquals(1, orbs.size());
            Enchantment enchantment = sharpness.value();
            assertEquals(Math.ceilDiv(enchantment.getMinCost(3), 2), orbs.getFirst().value);
            assertEquals(1, site.carried(Items.IRON_SWORD));
            assertTrue(site.player().getInventory().items.stream().noneMatch(ItemStack::isEnchanted));
            assertEquals(4, stone(site));
            assertEquals(0.5F, site.exhaustion());
        });
    }

    @Test
    void creativePlayersGrindForFree(MinecraftServer server) {
        HandworkSite.with(server, "grindstone", site -> {
            site.player().setGameMode(GameType.CREATIVE);
            site.hold(new ItemStack(Items.SANDSTONE)).clickTop(MIDDLE, MIDDLE);
            assertEquals(1, site.held().getCount());
            site.hold(new ItemStack(Items.FLINT)).clickTop(MIDDLE, MIDDLE);
            assertEquals(1, site.held().getCount());
            assertEquals(8, site.carried(stack("toolHeadArrow", "Flint", 1).getItem()));
            assertEquals(4, stone(site));
        });
    }

    @Test
    void settingsSurviveInTheItem(MinecraftServer server) {
        for (var setting : List.of(new Object[] {"grindstone", GrindstoneBlock.STONE, 5}, new Object[] {"dust_funnel", DustFunnelBlock.SIZE, 3})) {
            HandworkSite.with(server, (String) setting[0], site -> {
                var property = (IntegerProperty) setting[1];
                BlockState state = site.level().getBlockState(site.pos()).setValue(property, (int) setting[2]);
                ItemStack dropped = Block.getDrops(state, site.level(), site.pos(), null).getFirst();
                assertEquals(setting[2], StatefulDrops.read(dropped, property));
                site.hold(dropped);
                BlockHitResult ground = new BlockHitResult(Vec3.atCenterOf(site.pos().above()), Direction.UP, site.pos().above(), false);
                ((HandworkItem) dropped.getItem()).place(new BlockPlaceContext(site.level(), site.player(), InteractionHand.MAIN_HAND, dropped, ground));
                assertEquals(setting[2], site.level().getBlockState(site.pos().above()).getValue(property));
                ItemStack plain = Block.getDrops(state.setValue(property, 0), site.level(), site.pos(), null).getFirst();
                assertFalse(plain.has(DataComponents.BLOCK_STATE) && !plain.get(DataComponents.BLOCK_STATE).isEmpty());
            });
        }
    }

    // Sifting table

    private static ItemStack slot(HandworkSite site, int slot) {
        return ((HandworkBlockEntity) site.level().getBlockEntity(site.pos())).slots().getStackInSlot(slot);
    }

    private static boolean hasResults(HandworkSite site) {
        return IntStream.rangeClosed(1, 12).anyMatch(slot -> !slot(site, slot).isEmpty());
    }

    @Test
    void siftingTakesTwoSecondsAndGoesOnByItself(MinecraftServer server) {
        HandworkSite.with(server, "sifting_table", site -> {
            HandworkSite.setTime(site.level(), 1000);
            site.level().random.setSeed(3);
            site.hold(new ItemStack(Items.GRAVEL, 5)).clickTop(MIDDLE, MIDDLE);
            assertEquals(4, site.held().getCount());
            assertEquals(1, slot(site, 0).getCount());
            site.pass(60);
            assertFalse(slot(site, 0).isEmpty(), "Nobody has started yet");
            site.clickTop(MIDDLE, MIDDLE);
            assertEquals(4, site.held().getCount());
            site.pass(39);
            assertFalse(slot(site, 0).isEmpty());
            site.pass(1);
            assertTrue(slot(site, 0).isEmpty());
            assertTrue(hasResults(site));
            float once = site.exhaustion();
            assertTrue(once > 0);

            // As long as something lies below, nothing more happens.
            site.items(Direction.UP).insertItem(0, new ItemStack(Items.GRAVEL), false);
            site.pass(60);
            assertFalse(slot(site, 0).isEmpty());
            site.clickSide(Direction.EAST);
            assertFalse(hasResults(site));
            site.pass(40);
            assertTrue(slot(site, 0).isEmpty());
            assertEquals(2 * once, site.exhaustion(), 1e-4);

            site.clickSide(Direction.EAST);
            site.items(Direction.UP).insertItem(0, new ItemStack(Items.GRAVEL), false);
            site.player().setPos(Vec3.atCenterOf(site.pos().east(20)));
            site.pass(60);
            assertFalse(slot(site, 0).isEmpty(), "They walked away");
        });
    }

    @Test
    void hasteMakesSiftingFaster(MinecraftServer server) {
        HandworkSite.with(server, "sifting_table", site -> {
            HandworkSite.setTime(site.level(), 1000);
            site.player().addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1000, 0));
            site.hold(new ItemStack(Items.GRAVEL)).clickTop(MIDDLE, MIDDLE);
            site.clickTop(MIDDLE, MIDDLE);
            site.pass(19);
            assertFalse(slot(site, 0).isEmpty());
            site.pass(1);
            assertTrue(slot(site, 0).isEmpty());
        });
    }

    @Test
    void pipesOnlyGiveWhatCanBeSifted(MinecraftServer server) {
        HandworkSite.with(server, "sifting_table", site -> {
            var items = site.items(Direction.NORTH);
            assertEquals(1, items.insertItem(0, new ItemStack(Items.SADDLE), false).getCount());
            assertEquals(63, items.insertItem(0, new ItemStack(Items.GRAVEL, 64), true).getCount());
            assertEquals(63, items.insertItem(0, new ItemStack(Items.GRAVEL, 64), false).getCount());
            assertEquals(64, items.insertItem(0, new ItemStack(Items.GRAVEL, 64), false).getCount());
            assertEquals(1, items.insertItem(1, new ItemStack(Items.GRAVEL), false).getCount());
            assertTrue(items.extractItem(0, 1, false).isEmpty());
            site.entity(SiftingTableBlockEntity.class).slots().setStackInSlot(12, new ItemStack(Items.FLINT, 9));
            assertEquals(9, items.extractItem(12, 64, false).getCount());
        });
    }

    // Dust funnel

    private static DustFunnelBlockEntity funnel(HandworkSite site) {
        return site.entity(DustFunnelBlockEntity.class);
    }

    private static void setSize(HandworkSite site, int size) {
        site.level().setBlockAndUpdate(site.pos(), site.level().getBlockState(site.pos()).setValue(DustFunnelBlock.SIZE, size));
    }

    @Test
    void aFunnelJoinsSmallPilesAndLosesNothing(MinecraftServer server) {
        HandworkSite.with(server, "dust_funnel", site -> {
            setSize(site, 1);
            site.level().setBlockAndUpdate(site.pos().above(), Blocks.CHEST.defaultBlockState());
            site.level().setBlockAndUpdate(site.pos().below(), Blocks.CHEST.defaultBlockState());
            ChestBlockEntity above = (ChestBlockEntity) site.level().getBlockEntity(site.pos().above());
            ChestBlockEntity below = (ChestBlockEntity) site.level().getBlockEntity(site.pos().below());
            above.setItem(3, stack("dustSmall", "Copper", 10));
            above.setItem(4, stack("dustTiny", "Copper", 5));
            above.setItem(5, stack("dust", "Tin", 3));
            site.pass(300);
            assertEquals(3, below.getItem(0).getCount());
            assertTrue(below.getItem(0).is(stack("dust", "Copper", 1).getItem()));
            // 10 / 4 + 5 / 9 - 3
            long rest = 10 * UNIT / 4 + 5 * UNIT / 9 - 3 * UNIT;
            assertEquals(rest, funnel(site).amount());
            assertEquals(3, above.getItem(5).getCount(), "Tin has to wait");
            DustFunnelBlockEntity loaded = site.saveAndLoad(DustFunnelBlockEntity.class);
            assertEquals(rest, loaded.amount());
            assertEquals("Copper", loaded.material().name());

            site.hold(GTTools.MAGNIFYING_GLASS.toStack()).clickSide(Direction.NORTH);
            assertEquals(2, site.messages().size());
            var dropped = site.site().itemsDroppedBy(() -> site.hold(tool(GTTools.PINCERS.get())).clickSide(Direction.NORTH));
            assertEquals(1, dropped.size());
            assertTrue(ItemStack.matches(stack("dustDiv72", "Copper", 4), dropped.getFirst().getItem()));
            assertNull(funnel(site).material());
            site.pass(300);
            assertEquals(3, below.getItem(1).getCount());
        });
    }

    @Test
    void aFunnelTakesDustApart(MinecraftServer server) {
        HandworkSite.with(server, "dust_funnel", site -> {
            site.hold(tool(GTTools.MONKEY_WRENCH.get()));
            for (int i = 0; i < 4; i++) site.clickSide(Direction.NORTH);
            assertEquals(4, site.level().getBlockState(site.pos()).getValue(DustFunnelBlock.SIZE));
            assertEquals(4, site.messages().size());
            site.hold(stack("dust", "Copper", 2)).clickTop(MIDDLE, MIDDLE);
            assertTrue(site.held().isEmpty());
            int drops = 0;
            // Without an inventory below, the pieces fall out one by one.
            var dropped = site.site().itemsDroppedBy(() -> site.pass(400));
            for (var item : dropped) drops += item.getItem().getCount();
            assertEquals(2 * 72, drops);
            assertNull(funnel(site).material());
        });
    }

    @Test
    void aFunnelOnlyTakesDustFromAboveAndTheSides(MinecraftServer server) {
        HandworkSite.with(server, "dust_funnel", site -> {
            ItemStack dust = stack("dust", "Copper", 9);
            assertEquals(9, site.items(Direction.DOWN).insertItem(0, dust, false).getCount());
            assertEquals(1, site.items(Direction.UP).insertItem(0, new ItemStack(Items.IRON_INGOT), false).getCount());
            assertTrue(site.items(Direction.EAST).insertItem(0, dust.copy(), false).isEmpty());
            assertEquals(9, site.items(Direction.EAST).insertItem(0, dust.copy(), false).getCount());
            assertTrue(site.items(Direction.DOWN).extractItem(0, 9, false).isEmpty());
            var dropped = site.site().itemsDroppedBy(() -> site.level().destroyBlock(site.pos(), false));
            assertEquals(9, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    // Mold for coins

    @Test
    void aHammerMakesCoinsOutOfTinyPlates(MinecraftServer server) {
        HandworkSite.with(server, "coinage_mold", site -> {
            ItemStack plates = stack("plateTiny", "Gold", 2);
            Item coin = BuiltInRegistries.ITEM.get(GregTech.id("coin/gold"));
            site.hold(new ItemStack(Items.GOLD_INGOT)).clickTop(MIDDLE, MIDDLE);
            assertEquals(1, site.held().getCount());
            site.hold(plates.copy()).clickTop(MIDDLE, MIDDLE);
            assertEquals(1, site.held().getCount());
            assertTrue(site.items(Direction.DOWN).extractItem(0, 1, true).isEmpty());
            site.hold(tool(GTTools.HARD_HAMMER.get())).clickSide(Direction.NORTH);
            assertTrue(slot(site, 0).is(plates.getItem()) || site.carried(plates.getItem()) > 0, "Only from above");
            if (slot(site, 0).isEmpty()) site.items(Direction.UP).insertItem(0, plates.copyWithCount(1), false);
            site.hold(tool(GTTools.HARD_HAMMER.get())).clickTop(MIDDLE, MIDDLE);
            assertTrue(slot(site, 0).is(coin));
            assertTrue(ToolWear.current(site.held()) > 0);
            assertEquals(1, site.items(Direction.DOWN).extractItem(0, 1, true).getCount());
            site.hold(ItemStack.EMPTY).clickSide(Direction.NORTH);
            assertEquals(1, site.carried(coin));
            assertEquals(1, site.items(Direction.UP).insertItem(0, plates.copy(), false).getCount());

            // Any metal will do.
            site.entity(CoinageMoldBlockEntity.class).slots().setStackInSlot(0, stack("plateTiny", "Tin", 1));
            assertTrue(site.entity(CoinageMoldBlockEntity.class).strike());
            assertTrue(slot(site, 0).is(BuiltInRegistries.ITEM.get(GregTech.id("coin/tin"))));
            assertFalse(site.entity(CoinageMoldBlockEntity.class).strike(), "It is a coin already");
        });
    }

    // All of them

    @Test
    void theyAreAsStrongAsInTheOriginal(MinecraftServer server) {
        assertEquals(11, GTHandwork.all().size());
        GTHandwork.all().forEach(block -> HandworkSite.with(server, block.getId().getPath(), site -> {
            var definition = block.get().definition();
            BlockState state = block.get().defaultBlockState();
            boolean isMold = block.get() instanceof CoinageMoldBlock;
            assertEquals(isMold ? 6 : 1, state.getDestroySpeed(site.level(), site.pos()));
            assertEquals(definition.parameters().getFloat("gt.resistance"), state.getExplosionResistance(site.level(), site.pos(), null));
            assertEquals(16, new ItemStack(block).getMaxStackSize());
            assertEquals(isMold, state.requiresCorrectToolForDrops());
            boolean isWooden = block.getId().getPath().startsWith("wooden");
            assertTrue(state.is(isWooden ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE));
            assertEquals(isWooden ? 100 : 0, state.getFlammability(site.level(), site.pos(), Direction.UP));
            assertTrue(Block.getDrops(state, site.level(), site.pos(), null).getFirst().is(block.asItem()));
            // Never a signal, because the original's inventories do not have one either.
            assertFalse(state.hasAnalogOutputSignal());
        }));
    }
}
