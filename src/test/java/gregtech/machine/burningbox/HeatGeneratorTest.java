package gregtech.machine.burningbox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeatGeneratorTest {
    @Test
    void coalInABrickBoxBurnsFor625Ticks() {
        HeatGenerator heat = new HeatGenerator(16, 2_500);
        // 1600 burn ticks * 25 energy = 40000, of which a quarter becomes heat.
        heat.addFuel(40_000);
        assertEquals(10_000, heat.energy());
        int ticks = 0;
        while (heat.canBurn()) {
            heat.burnOneTick();
            ticks++;
        }
        assertEquals(625, ticks);
    }

    @Test
    void roundsHeatDown() {
        HeatGenerator heat = new HeatGenerator(20, 4_500);
        heat.addFuel(25);
        assertEquals(11, heat.energy()); // 11.25
    }

    @Test
    void refuelsBelowTwiceTheRate() {
        HeatGenerator heat = new HeatGenerator(16, 10_000);
        heat.setEnergy(32);
        assertFalse(heat.needsFuel());
        heat.setEnergy(31);
        assertTrue(heat.needsFuel());
    }
}
