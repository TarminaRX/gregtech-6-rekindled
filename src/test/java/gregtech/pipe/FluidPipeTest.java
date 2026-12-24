package gregtech.pipe;

import gregtech.registry.GTFluids;
import gregtech.registry.GTPipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.stream.IntStream;

import static gregtech.pipe.PipeSite.fill;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class FluidPipeTest {
    /** Compares with the call for bronze in the original: 150 L, gas proof, hurts on touch, up to 1.25 times 1357 K. */
    @Test
    void numbersAreThoseOfTheOriginal(MinecraftServer server) {
        assertEquals(280, GTPipes.fluidPipes().count());
        long[] capacities = {150, 300, 900, 1800, 3600, 900, 300};
        for (PipeSize size : PipeSize.values()) {
            FluidPipeType bronze = GTPipes.fluidPipes().map(pipe -> pipe.get().type())
                    .filter(type -> type.size() == size && type.material().name().equals("Bronze")).findFirst().orElseThrow();
            assertEquals(capacities[size.ordinal()], bronze.capacity());
            assertEquals(1696, bronze.maxTemperature());
            assertTrue(bronze.gasProof() && bronze.hurtsOnTouch());
            assertFalse(bronze.acidProof() || bronze.plasmaProof() || bronze.magicProof());
        }
        // Every one keeps its own number, and none appears twice.
        assertEquals(280, GTPipes.fluidPipes().map(pipe -> pipe.getId()).distinct().count());
    }

    @Test
    void contentsSpreadEvenlyAndNothingIsLost(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(5, "medium/bronze");
            assertEquals(900, fill(row[0], "steam", 1000));
            for (int tick = 0; tick < 200; tick++) {
                site.tick(1);
                assertEquals(900, total(row));
            }
            assertTrue(Arrays.stream(row).allMatch(pipe -> pipe.amountIn(0) > 0), amounts(row));
        });
    }

    /** A pipe never gives something back to where it just got it from, so what arrives stays for a tick. */
    @Test
    void doesNotFlowBack(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(2, "medium/bronze");
            fill(row[0], "steam", 900);
            site.tick(1);
            // The second one had its turn as well, but may not answer yet.
            assertEquals(450, row[1].amountIn(0));
            site.tick(1);
            assertEquals(900, total(row));
        });
    }

    /** What comes in from a machine does not flow back into it either. */
    @Test
    void machinesDoNotGetBackWhatTheyPumpIn(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(3, "medium/bronze");
            IFluidHandler west = row[1].access(Direction.WEST);
            assertEquals(300, west.fill(steam(300), FluidAction.EXECUTE));
            site.tick(1);
            assertEquals(0, row[0].amountIn(0));
            assertEquals(300, total(row));
        });
    }

    @Test
    void onlyConnectedSidesLetThrough(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/bronze", Direction.EAST);
            IFluidHandler east = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.EAST);
            IFluidHandler west = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.WEST);
            assertEquals(0, west.fill(steam(100), FluidAction.EXECUTE));
            assertEquals(100, east.fill(steam(100), FluidAction.SIMULATE));
            assertEquals(0, pipe.amountIn(0));
            assertEquals(100, east.fill(steam(100), FluidAction.EXECUTE));
            assertEquals(0, east.fill(new FluidStack(GTFluids.get("water"), 100), FluidAction.EXECUTE));
            assertTrue(west.drain(steam(100), FluidAction.EXECUTE).isEmpty());
            assertTrue(east.drain(100, FluidAction.EXECUTE).isEmpty());
            assertEquals(60, east.drain(steam(60), FluidAction.EXECUTE).getAmount());
            assertEquals(40, pipe.amountIn(0));
        });
    }

    @Test
    void bundlesKeepFluidsApart(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(3, "quadruple/bronze");
            fill(row[0], "steam", 900);
            fill(row[0], "water", 600);
            fill(row[0], "hydrogen", 300);
            site.tick(100);
            assertEquals(900 + 600 + 300, total(row));
            for (FluidPipeBlockEntity pipe : row) {
                long kinds = IntStream.range(0, 4).filter(tank -> pipe.amountIn(tank) > 0)
                        .mapToObj(tank -> pipe.contentOf(tank).getFluid()).distinct().count();
                long used = IntStream.range(0, 4).filter(tank -> pipe.amountIn(tank) > 0).count();
                assertEquals(kinds, used);
            }
            assertTrue(row[2].amountIn(0) > 0);
        });
    }

    @Test
    void fillsCauldronsByThirds(MinecraftServer server) {
        PipeSite.on(server, site -> {
            var level = site.site().level;
            BlockPos cauldron = site.center().below();
            FluidPipeBlockEntity pipe = site.place(site.center(), "large/bronze", Direction.DOWN);
            fill(pipe, "water", 700);
            site.tick(1);
            assertEquals(700, pipe.amountIn(0));
            level.setBlockAndUpdate(cauldron, Blocks.CAULDRON.defaultBlockState());
            site.tick(1);
            assertEquals(2, level.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL));
            assertEquals(33, pipe.amountIn(0));
            fill(pipe, "ic2distilledwater", 500);
            assertEquals(33, pipe.amountIn(0));
            fill(pipe, "water", 1000);
            site.tick(1);
            assertEquals(3, level.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL));
            assertEquals(33 + 1000 - 334, pipe.amountIn(0));

            level.setBlockAndUpdate(cauldron, Blocks.CAULDRON.defaultBlockState());
            FluidPipeBlockEntity hot = site.place(site.center(), "large/tungsten", Direction.DOWN);
            fill(hot, "lava", 1000);
            site.tick(5);
            assertEquals(1000, hot.amountIn(0));
            assertTrue(level.getBlockState(cauldron).is(Blocks.CAULDRON));
        });
    }

    /** Wood holds back water, but steam escapes with 8 L per tick and burns whoever is near. */
    @Test
    void gasLeaksOutOfWood(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/wood");
            LivingEntity pig = spawn(site, EntityType.PIG, site.center().east(2));
            fill(pipe, "water", 100);
            site.tick(1);
            assertEquals(100, pipe.amountIn(0));
            assertEquals(pig.getMaxHealth(), pig.getHealth());

            pipe = site.place(site.center().above(), "medium/wood");
            pipe.getLevel().random.setSeed(1); // Steam is too hot for wood, so one pipe in a hundred burns up right away.
            fill(pipe, "steam", 100);
            site.tick(1);
            assertEquals(92, pipe.amountIn(0));
            // Twice the damage of a touch: 2 * (373 - 300) / 50.
            assertEquals(pig.getMaxHealth() - 2 * 73 / 50F, pig.getHealth(), 0.01);
        });
    }

    @Test
    void acidEatsPipesAndPoisons(MinecraftServer server) {
        PipeSite.on(server, site -> {
            LivingEntity pig = spawn(site, EntityType.PIG, site.center().east());
            LivingEntity skeleton = spawn(site, EntityType.SKELETON, site.center().west());
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/steel");
            fill(pipe, "sulfuricacid", 1000);
            site.tick(1);
            if (!pipe.isRemoved()) assertEquals(1000 - 16, pipe.amountIn(0));
            assertEquals(pig.getMaxHealth() - 2, pig.getHealth(), 0.01);
            assertEquals(200, pig.getEffect(MobEffects.POISON).getDuration());
            assertFalse(skeleton.hasEffect(MobEffects.POISON));

            var dropped = site.site().itemsDroppedBy(() -> {
                for (int tick = 0; tick < 5000 && !pipe.isRemoved(); tick++) {
                    fill(pipe, "sulfuricacid", 1000);
                    site.tick(1);
                }
            });
            assertTrue(pipe.isRemoved());
            assertTrue(site.state(site.center()).isAir());
            assertEquals(0, dropped.size());

            FluidPipeBlockEntity proof = site.place(site.center(), "medium/stainless_steel");
            fill(proof, "sulfuricacid", 1000);
            site.tick(500);
            assertEquals(1000, proof.amountIn(0));
        });
    }

    /** Wood stands 340 K and lava has 1300 K. */
    @Test
    void tooMuchHeatSetsPipesOnFire(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/wood");
            site.site().level.setBlockAndUpdate(site.center().below(2), Blocks.NETHERRACK.defaultBlockState());
            fill(pipe, "lava", 300);
            site.tick(1);
            assertEquals(1300, pipe.temperature());
            assertTrue(site.state(site.center().below()).is(Blocks.FIRE));
            for (int tick = 0; tick < 5000 && !pipe.isRemoved(); tick++) site.tick(1);
            assertTrue(pipe.isRemoved());
        });
    }

    @Test
    void emptyPipesCoolDownSlowly(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/bronze");
            fill(pipe, "lava", 100);
            site.tick(1);
            pipe.access(null).drain(new FluidStack(GTFluids.get("lava"), 100), FluidAction.EXECUTE);
            site.tick(10);
            assertEquals(1290, pipe.temperature());
        });
    }

    /** A touch of steam does (373 - 300) / 50, and never less than one. Invar does not let the heat through. */
    @Test
    void hotPipesHurtOnTouch(MinecraftServer server) {
        PipeSite.on(server, site -> {
            for (String material : new String[] {"bronze", "invar"}) {
                LivingEntity pig = spawn(site, EntityType.PIG, site.center().east(4));
                FluidPipeBlockEntity pipe = site.place(site.center(), "medium/" + material);
                fill(pipe, "steam", 100);
                site.tick(1);
                site.state(site.center()).entityInside(site.site().level, site.center(), pig);
                float expected = material.equals("bronze") ? 73 / 50F : 0;
                assertEquals(pig.getMaxHealth() - expected, pig.getHealth(), 0.01, material);
                pig.discard();
            }
        });
    }

    @Test
    void contentsMoveOnWhenAPipeIsRemoved(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(3, "medium/bronze");
            fill(row[1], "steam", 900);
            site.site().level.removeBlock(row[1].getBlockPos(), false);
            assertEquals(900, total(row[0], row[2]));
        });
    }

    @Test
    void contentsAreSaved(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "quadruple/infinity");
            pipe.fill(null, FluidKind.of(steam(1)), Integer.MAX_VALUE, true);
            pipe.fill(null, FluidKind.of(steam(1)), Integer.MAX_VALUE, true);
            fill(pipe, "water", 5);
            CompoundTag saved = pipe.saveWithFullMetadata(server.registryAccess());
            FluidPipeBlockEntity loaded = (FluidPipeBlockEntity) BlockEntity.loadStatic(
                    site.center(), pipe.getBlockState(), saved, server.registryAccess());
            assertEquals(2L * Integer.MAX_VALUE, loaded.amountIn(0));
            assertEquals(GTFluids.get("steam"), loaded.contentOf(0).getFluid());
            assertEquals(5, loaded.amountIn(1));
            // Clients do not hear about any of it.
            assertTrue(pipe.getUpdateTag(server.registryAccess()).isEmpty());
            assertNull(pipe.getUpdatePacket());
        });
    }

    static LivingEntity spawn(PipeSite site, EntityType<? extends LivingEntity> type, BlockPos pos) {
        LivingEntity creature = type.create(site.site().level);
        creature.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        assertTrue(site.site().level.addFreshEntity(creature));
        return creature;
    }

    private static FluidStack steam(int amount) {
        return new FluidStack(GTFluids.get("steam"), amount);
    }

    static long total(FluidPipeBlockEntity... pipes) {
        long total = 0;
        for (FluidPipeBlockEntity pipe : pipes) {
            for (int tank = 0; tank < pipe.type().size().tanks(); tank++) total += pipe.amountIn(tank);
        }
        return total;
    }

    private static String amounts(FluidPipeBlockEntity... pipes) {
        return Arrays.toString(Arrays.stream(pipes).mapToLong(pipe -> pipe.amountIn(0)).toArray());
    }
}
