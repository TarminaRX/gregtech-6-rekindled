package gregtech.fluid.world;

import gregtech.ServerWorldExtension;
import gregtech.registry.GTFluids;
import gregtech.registry.GTWorldFluids;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class FiniteFluidTest {
    @Test
    void blocksKnowTheirFluids(MinecraftServer server) {
        for (WorldFluidKind kind : WorldFluidKind.values()) {
            for (int eighths = 1; eighths <= 8; eighths++) {
                BlockState state = FluidSite.of(kind, eighths);
                FluidState fluid = state.getFluidState();
                assertEquals(eighths == 8, fluid.isSource(), kind + " " + eighths);
                assertEquals(eighths, fluid.getAmount());
                assertSame(state, fluid.createLegacyBlock());
                assertTrue(GTFluids.definitionOf(fluid.getType()).orElseThrow().name().equals(kind.fluidName()));
            }
        }
        assertTrue(FluidSite.of(WorldFluidKind.LIGHT_OIL, 16).getFluidState().isSource());
        assertEquals(2000, ((WorldFluidBlock) WorldFluidKind.LIGHT_OIL.block()).contents(FluidSite.of(WorldFluidKind.LIGHT_OIL, 16)).getAmount());
    }

    /** Oil spreads out, but never becomes more or less. */
    @Test
    void oilSpreadsAndKeepsItsAmount(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            site.set(0, 3, 0, FluidSite.of(WorldFluidKind.MEDIUM_OIL, 8));
            for (int i = 0; i < 40; i++) {
                site.flow(1);
                assertEquals(8, site.eighths(WorldFluidKind.MEDIUM_OIL), "after " + i);
            }
            // Two eighths stay together if they are surrounded by single ones.
            assertTrue(site.count(state -> state.is(WorldFluidKind.MEDIUM_OIL.block())) >= 6);
        }
    }

    /** What is under pressure shoots up, and then lies there without pressure. */
    @Test
    void pressureMakesFountains(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            site.set(0, 0, 0, FluidSite.of(WorldFluidKind.HEAVY_OIL, 16));
            site.flow(1);
            assertEquals(1, FiniteFluidBlock.eighthsIn(site.get(0, 0, 0)));
            assertEquals(15, FiniteFluidBlock.eighthsIn(site.get(0, 1, 0)));
            site.flow(100);
            assertEquals(16, site.eighths(WorldFluidKind.HEAVY_OIL));
            assertEquals(0, site.count(state -> state.is(WorldFluidKind.HEAVY_OIL.block()) && FiniteFluidBlock.eighthsIn(state) > 8));
        }
    }

    @Test
    void gasRises(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) site.set(x, 6, z, Blocks.STONE);
            site.set(0, 0, 0, FluidSite.of(WorldFluidKind.NATURAL_GAS, 8));
            site.flow(30);
            assertEquals(8, site.eighths(WorldFluidKind.NATURAL_GAS));
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) assertTrue(site.get(x, 4, z).isAir(), "It hangs from the ceiling");
        }
    }

    /** Light oil floats on heavy oil. */
    @Test
    void heavierFluidsSink(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (int side = -1; side <= 1; side += 2) {
                for (int y = 0; y <= 2; y++) {
                    site.set(side, y, 0, Blocks.STONE);
                    site.set(0, y, side, Blocks.STONE);
                }
            }
            site.set(0, 0, 0, FluidSite.of(WorldFluidKind.LIGHT_OIL, 8));
            site.set(0, 1, 0, FluidSite.of(WorldFluidKind.HEAVY_OIL, 8));
            site.flow(10);
            assertTrue(site.get(0, 0, 0).is(WorldFluidKind.HEAVY_OIL.block()));
            assertTrue(site.get(0, 1, 0).is(WorldFluidKind.LIGHT_OIL.block()));
        }
    }

    @Test
    void oilAndGasBurnButHotWaterDoesNot(MinecraftServer server) {
        for (WorldFluidKind kind : new WorldFluidKind[] {WorldFluidKind.LIGHT_OIL, WorldFluidKind.NATURAL_GAS, WorldFluidKind.HOT_SPRING}) {
            try (FluidSite site = new FluidSite(server)) {
                site.set(0, 0, 0, FluidSite.of(kind, 8));
                site.set(1, 0, 0, Blocks.LAVA);
                site.get(0, 0, 0).tick(site.level, FluidSite.at(0, 0, 0), site.level.random);
                assertEquals(kind.burns(), site.get(0, 0, 0).is(Blocks.FIRE), kind.toString());
                assertEquals(kind.burns(), site.count(state -> state.is(Blocks.FIRE)) > 1, kind.toString());
            }
        }
    }

    @Test
    void theyDoWhatTheyDoToCreatures(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            Cow bather = standingIn(site, WorldFluidKind.HOT_SPRING);
            assertTrue(bather.hasEffect(MobEffects.REGENERATION) && bather.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 2);
            assertTrue(bather.isInWater());

            Cow oily = standingIn(site, WorldFluidKind.LIGHT_OIL);
            assertTrue(oily.hasEffect(MobEffects.BLINDNESS) && oily.hasEffect(MobEffects.POISON) && oily.hasEffect(MobEffects.CONFUSION));
            assertFalse(oily.isInWater() || oily.isInFluidType(), "One falls through oil");

            Cow sniffer = standingIn(site, WorldFluidKind.NATURAL_GAS);
            assertTrue(sniffer.hasEffect(MobEffects.POISON));
            assertFalse(sniffer.hasEffect(MobEffects.BLINDNESS));
        }
    }

    private static Cow standingIn(FluidSite site, WorldFluidKind kind) {
        for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) for (int z = -1; z <= 1; z++) site.set(x, y, z, FluidSite.of(kind, 8));
        Cow cow = EntityType.COW.create(site.level);
        cow.moveTo(FluidSite.CENTER.getX() + 0.5, FluidSite.CENTER.getY(), FluidSite.CENTER.getZ() + 0.5);
        cow.baseTick();
        for (int y = 0; y < 2; y++) site.get(0, y, 0).entityInside(site.level, FluidSite.at(0, y, 0), cow);
        return cow;
    }

    /** Springs sleep under their lake and go on forever once it is opened. */
    @Test
    void springsFillUpWhatIsTaken(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (int side = -1; side <= 1; side += 2) {
                site.set(side, 0, 0, Blocks.STONE);
                site.set(0, 0, side, Blocks.STONE);
            }
            site.set(0, -1, 0, GTWorldFluids.springs().get("liquid_heavy_oil").get());
            FluidSpringBlockEntity spring = (FluidSpringBlockEntity) site.level.getBlockEntity(FluidSite.at(0, -1, 0));
            spring.setInterval(1);
            site.set(0, 0, 0, FluidSite.of(WorldFluidKind.HEAVY_OIL, 8));
            for (int i = 0; i < 40; i++) spring.tick(site.level, spring.getBlockPos());
            assertFalse(spring.isActive());

            spring.give(site.level, FluidSite.at(0, 0, 0));
            assertEquals(16, site.eighths(WorldFluidKind.HEAVY_OIL));
            site.set(0, 0, 0, Blocks.AIR);
            spring.give(site.level, FluidSite.at(0, 0, 0));
            assertEquals(8, FiniteFluidBlock.eighthsIn(site.get(0, 0, 0)));

            // Lava has no pressure and fills the blocks beside it.
            site.set(1, 0, 0, Blocks.AIR);
            site.set(0, 0, 0, Blocks.AIR);
            site.set(0, -1, 0, GTWorldFluids.springs().get("lava").get());
            FluidSpringBlockEntity lava = (FluidSpringBlockEntity) site.level.getBlockEntity(FluidSite.at(0, -1, 0));
            lava.give(site.level, FluidSite.at(0, 0, 0));
            lava.give(site.level, FluidSite.at(0, 0, 0));
            assertEquals(2, site.count(state -> state.is(Blocks.LAVA) && state.getFluidState().isSource()));
        }
    }

    @Test
    void springsRememberThatTheyWereOpened(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            site.set(0, 0, 0, GTWorldFluids.springs().get("gas_natural_gas").get());
            FluidSpringBlockEntity spring = (FluidSpringBlockEntity) site.level.getBlockEntity(FluidSite.at(0, 0, 0));
            spring.setInterval(3000);
            var saved = spring.saveWithoutMetadata(server.registryAccess());
            saved.putBoolean("active", true);
            FluidSpringBlockEntity loaded = new FluidSpringBlockEntity(spring.getBlockPos(), spring.getBlockState());
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(3000, loaded.interval());
            assertTrue(loaded.isActive());
            assertEquals(-1, spring.getBlockState().getDestroySpeed(site.level, spring.getBlockPos()));
        }
    }
}
