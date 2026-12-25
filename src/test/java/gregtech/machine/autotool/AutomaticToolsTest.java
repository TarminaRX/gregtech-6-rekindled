package gregtech.machine.autotool;

import gregtech.GregTech;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.anvil.AnvilBlockEntity;
import gregtech.block.anvil.AnvilType;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.electric.ElectricEngineBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTBurners;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Automatic hammers and igniters, and what is in front of them. */
@ExtendWith(EphemeralTestServerProvider.class)
class AutomaticToolsTest {
    @Test
    void everyOneHasTheExportedValues(MinecraftServer server) {
        assertEquals(List.of(8L, 32L, 128L, 512L), GTBurners.hammers().stream().map(hammer -> hammer.get().input()).toList());
        assertEquals(List.of(1, 2, 3, 4), GTBurners.hammers().stream().map(hammer -> hammer.get().quality()).toList());
        assertEquals(List.of(8L, 32L, 128L, 512L, 2_048L, 8_192L), GTBurners.igniters().stream().map(igniter -> igniter.get().input()).toList());
        assertEquals(List.of(0, 1, 2, 3, 4, 5), GTBurners.igniters().stream().map(igniter -> igniter.get().quality()).toList());
    }

    /** An electric engine drives a hammer, which stands on an anvil. */
    @Test
    void joinsIngotsOnAnAnvil(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var hammer = site.machine(site.center(), "automatic_hammer/bronze", Direction.DOWN, AutoHammerBlockEntity.class);
            var engine = site.machine(site.center().above(), "engine/electric/lv", Direction.DOWN, ElectricEngineBlockEntity.class);
            AnvilBlockEntity anvil = anvil(site, site.center().below(), Direction.NORTH);
            anvil.setItem(0, stack("ingot", "Copper", 3));
            anvil.setItem(1, stack("ingot", "Copper", 3));
            long durability = anvil.durability();
            List<ItemEntity> made = site.site().itemsDroppedBy(() -> {
                for (int i = 0; i < 2_000; i++) {
                    engine.insert(EnergyType.ELECTRICITY, 32, 1, false);
                    site.tick(engine, hammer);
                }
            });
            assertTrue(anvil.isEmpty());
            assertEquals(3, made.size());
            made.forEach(drop -> {
                assertTrue(ItemStack.matches(stack("ingotDouble", "Copper", 1), drop.getItem()));
                assertEquals(site.center().below().getY() + 1.2, drop.getY(), 1e-6);
            });
            assertTrue(anvil.durability() < durability);
            // An anvil never breaks because there is nothing on it.
            assertTrue(site.state(site.center().below()).getBlock() instanceof AnvilBlock);
        });
    }

    /** From the side it bends. The middle of an anvil belongs to the half that bends widely. */
    @Test
    void bendsPlatesFromTheSide(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    AnvilBlockEntity anvil = anvil(site, site.center(), facing);
                    anvil.setItem(0, stack("plate", "Copper", 1));
                    List<ItemEntity> made = site.site().itemsDroppedBy(() -> assertEquals(HammerBlow.Result.HIT,
                            new HammerBlow(site.site().level, site.center(), side).strike(100, 1)));
                    // MultiTileEntityAnvil: the thin end is at Z- for X-, Z+ for X+, X- for Z- and X+ for Z+.
                    Direction thin = switch (facing) {
                        case WEST -> Direction.NORTH;
                        case EAST -> Direction.SOUTH;
                        case NORTH -> Direction.WEST;
                        default -> Direction.EAST;
                    };
                    String expected = side == thin ? "foil" : "plateCurved";
                    assertTrue(made.getFirst().getItem().is(stack(expected, "Copper", 1).getItem()),
                            facing + " from " + side + ": " + made.getFirst().getItem());
                }
            }
        });
    }

    @Test
    void crushesBlocksThatItIsStrongEnoughFor(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var hammer = site.machine(site.center(), "automatic_hammer/bronze", Direction.EAST, AutoHammerBlockEntity.class);
            BlockPos front = site.center().east();
            assertTrue(strike(site, hammer, front, Blocks.COBBLESTONE.defaultBlockState(), 99).isEmpty());
            assertTrue(site.state(front).is(Blocks.COBBLESTONE), "A hardness of 2 needs 100 KU");
            List<ItemEntity> gravel = strike(site, hammer, front, Blocks.COBBLESTONE.defaultBlockState(), 100);
            assertTrue(gravel.getFirst().getItem().is(Items.GRAVEL));
            assertTrue(site.state(front).isAir());
            // Bricks have a recipe of their own, planks are nothing for a hammer, and obsidian needs a better one.
            assertEquals(3, strike(site, hammer, front, Blocks.BRICKS.defaultBlockState(), 1_000).getFirst().getItem().getCount());
            assertTrue(strike(site, hammer, front, Blocks.OAK_PLANKS.defaultBlockState(), 1_000).isEmpty());
            assertTrue(strike(site, hammer, front, Blocks.OBSIDIAN.defaultBlockState(), 100_000).isEmpty());
            assertTrue(strike(site, hammer, front, Blocks.BEDROCK.defaultBlockState(), 100_000).isEmpty());
            assertTrue(site.state(front).is(Blocks.BEDROCK));
            // Without a recipe, a block drops what it always does.
            assertTrue(strike(site, hammer, front, Blocks.FURNACE.defaultBlockState(), 1_000).getFirst().getItem().is(Items.FURNACE));
        });
    }

    /** All blocks fall under the hammer the way they do under a pickaxe-like tool in somebody's hand. */
    private static List<ItemEntity> strike(ElectricSite site, AutoHammerBlockEntity hammer, BlockPos pos, BlockState block, long energy) {
        site.site().level.setBlockAndUpdate(pos, block);
        hammer.process().load(energy, true);
        return site.site().itemsDroppedBy(() -> site.tick(hammer));
    }

    @Test
    void takesStrokesFromBehindOnlyAndExplodesIfTheyAreTooStrong(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var hammer = site.machine(site.center(), "automatic_hammer/steel", Direction.EAST, AutoHammerBlockEntity.class);
            for (Direction side : Direction.values()) {
                EnergyReceiver receiver = site.receiver(site.center(), side);
                if (side == Direction.WEST) assertEquals(1, receiver.insert(EnergyType.PISTON, 3, 1, false));
                else assertNull(receiver);
            }
            assertEquals(0, hammer.process().energy());
            assertEquals(0, site.insert(site.center(), Direction.WEST, EnergyType.ROTATION, 32, 1));
            assertEquals(1, site.insert(site.center(), Direction.WEST, EnergyType.PISTON, 64, 1));
            assertEquals(64, hammer.process().energy());
            assertEquals(1, site.receiver(site.center(), Direction.WEST).insert(EnergyType.PISTON, 65, 1, true));
            assertFalse(hammer.isRemoved());
            site.insert(site.center(), Direction.WEST, EnergyType.PISTON, 65, 1);
            assertTrue(site.state(site.center()).isAir());
        });
    }

    @Test
    void lightsABurningBoxFromAnySide(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var box = site.site().place(site.center(), "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL));
            var igniter = site.machine(site.center().south(), "automatic_igniter/lv", Direction.NORTH, AutoIgniterBlockEntity.class);
            assertNull(site.receiver(igniter.getBlockPos(), Direction.NORTH));
            for (int i = 0; i < 20; i++) site.tick(igniter, box);
            assertFalse(box.getBlockState().getValue(BurningBoxBlock.LIT));
            assertEquals(1, site.insert(igniter.getBlockPos(), Direction.UP, EnergyType.ELECTRICITY, 32, 5));
            for (int i = 0; i < 10; i++) site.tick(igniter, box);
            assertTrue(box.getBlockState().getValue(BurningBoxBlock.LIT));
            assertTrue(box.storedEnergy() > 0);
            assertEquals(0, igniter.process().energy());

            igniter.switchOn(false);
            assertEquals(0, site.insert(igniter.getBlockPos(), Direction.UP, EnergyType.ELECTRICITY, 32, 5));
            assertTrue(site.receiver(igniter.getBlockPos(), Direction.UP).takes(EnergyType.ELECTRICITY), "Wires stay connected");
        });
    }

    @Test
    void lightsOtherThingsAsWell(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var level = site.site().level;
            BlockPos pos = site.center();
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            assertTrue(Ignition.light(level, pos, Direction.UP));
            assertTrue(site.state(pos).is(Blocks.FIRE));
            assertFalse(Ignition.light(level, pos, Direction.UP));

            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            assertFalse(Ignition.light(level, pos, Direction.UP));
            level.setBlockAndUpdate(pos, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            assertTrue(Ignition.light(level, pos, Direction.UP));
            assertTrue(site.state(pos).getValue(CampfireBlock.LIT));
            level.setBlockAndUpdate(pos, Blocks.TNT.defaultBlockState());
            assertTrue(Ignition.light(level, pos, Direction.UP));
            assertTrue(site.state(pos).isAir());
        });
    }

    @Test
    void energyIsSaved(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var hammer = site.machine(site.center(), "automatic_hammer/steel", Direction.EAST, AutoHammerBlockEntity.class);
            hammer.process().load(77, true);
            var loaded = site.machine(site.center().above(), "automatic_hammer/steel", Direction.EAST, AutoHammerBlockEntity.class);
            loaded.loadWithComponents(hammer.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertEquals(77, loaded.process().energy());
            assertTrue(loaded.process().isPullingBack());
            var igniter = site.machine(site.center(), "automatic_igniter/ulv", Direction.EAST, AutoIgniterBlockEntity.class);
            igniter.process().load(8, true);
            var loadedIgniter = site.machine(site.center().above(), "automatic_igniter/ulv", Direction.EAST, AutoIgniterBlockEntity.class);
            loadedIgniter.loadWithComponents(igniter.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertEquals(8, loadedIgniter.process().energy());
            assertFalse(loadedIgniter.isSwitchedOn());
            // Hooks for other tests and tools go through the capability, too.
            assertEquals(loadedIgniter, site.site().level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center().above(), Direction.UP));
        });
    }

    private static AnvilBlockEntity anvil(ElectricSite site, BlockPos pos, Direction facing) {
        AnvilType bronze = GTAnvils.byType().keySet().stream().filter(type -> type.material().name().equals("Bronze")).findFirst().orElseThrow();
        Block block = GTAnvils.byType().get(bronze).get();
        site.site().level.removeBlock(pos, false);
        site.site().level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(AnvilBlock.FACING, facing));
        return (AnvilBlockEntity) site.site().level.getBlockEntity(pos);
    }

    private static ItemStack stack(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        assertFalse(stack.isEmpty(), () -> GregTech.MOD_ID + " has no " + form + " of " + material + " in " + BuiltInRegistries.ITEM.size());
        return stack;
    }
}
