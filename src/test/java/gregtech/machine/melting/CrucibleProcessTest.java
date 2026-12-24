package gregtech.machine.melting;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The expected numbers are worked out by hand from the original's formulas. */
class CrucibleProcessTest {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final long ROOM = 293;

    private final Events events = new Events();
    private final CrucibleProcess ceramic = new CrucibleProcess(material("Ceramic"), false);

    private static final class Events implements CrucibleProcess.Surroundings {
        final List<String> seen = new ArrayList<>();

        @Override
        public void fizz() {
            seen.add("fizz");
        }

        @Override
        public void boilAway(Material material, long amount) {
            seen.add("boil " + material.name());
        }

        @Override
        public void explode(long strength) {
            seen.add("explode " + strength);
        }

        @Override
        public void dissolve() {
            seen.add("dissolve");
        }

        @Override
        public void meltDown(long temperature) {
            seen.add("melt down " + temperature);
        }
    }

    @Test
    void limitIsAQuarterAboveTheMeltingPoint() {
        assertEquals(2500, ceramic.maximumTemperature());
        assertEquals(1375, new CrucibleProcess(material("Stone"), false).maximumTemperature());
    }

    /** 7 units of ceramics weigh 636.5 kg, so an empty crucible needs 7 energy for each Kelvin. */
    @Test
    void heatWarmsTheCrucibleByItsWeight() {
        ceramic.addHeat(20);
        tick();
        assertEquals(ROOM + 2, ceramic.temperature());
        assertEquals(6, ceramic.energy());
    }

    /** One unit of copper adds 995.6 kg, which makes 17 energy for each Kelvin. */
    @Test
    void contentsNeedHeatAsWell() {
        assertTrue(ceramic.add(amounts("Copper", UNIT), ROOM));
        ceramic.addHeat(33);
        tick();
        assertEquals(ROOM + 1, ceramic.temperature());
        assertEquals(16, ceramic.energy());
    }

    @Test
    void coolsDownSlowlyAfterAWhile() {
        ceramic.addHeat(7 * 100);
        tick();
        assertEquals(ROOM + 100, ceramic.temperature());
        for (int i = 0; i < 99; i++) tick();
        assertEquals(ROOM + 100, ceramic.temperature());
        tick();
        assertEquals(ROOM + 99, ceramic.temperature());
        for (int i = 0; i < 10; i++) tick();
        assertEquals(ROOM + 98, ceramic.temperature());
    }

    /** Mixing 636.5 kg at 1293 K with 995.6 kg at 293 K: 1000 K * 636 / 1632 are left. */
    @Test
    void coldItemsCoolItDown() {
        ceramic.setTemperature(1293);
        ceramic.add(amounts("Copper", UNIT), ROOM);
        assertEquals(ROOM + 389, ceramic.temperature());
    }

    @Test
    void takesSixteenUnitsAndNotMore() {
        assertTrue(ceramic.add(amounts("Copper", 15 * UNIT), ROOM));
        assertFalse(ceramic.add(amounts("Copper", 2 * UNIT), ROOM));
        assertTrue(ceramic.add(amounts("Copper", UNIT), ROOM));
        assertEquals(255, ceramic.fillLevel(255));
        assertEquals(16 * UNIT, ceramic.contents().total());
    }

    @Test
    void threeCopperAndOneTinBecomeFourBronze() {
        put("Copper", 3 * UNIT);
        put("Tin", UNIT);
        heatTo(1356);
        assertEquals(0, amountOf("Bronze"));
        heatTo(1357);
        assertEquals(4 * UNIT, amountOf("Bronze"));
        assertEquals(1, ceramic.contents().materials().size());
    }

    @Test
    void whatDoesNotFitTheMixtureIsLeftOver() {
        put("Copper", 4 * UNIT);
        put("Tin", UNIT);
        heatTo(1400);
        assertEquals(4 * UNIT, amountOf("Bronze"));
        // Copper that is left over on its own becomes annealed copper.
        assertEquals(UNIT, amountOf("Copper") + amountOf("AnnealedCopper"));
    }

    /** Malachite gives a sixth of its amount as copper, cassiterite three quarters as tin. */
    @Test
    void oreBecomesMetal() {
        put("Malachite", 6 * UNIT);
        heatTo(material("Malachite").meltingPoint());
        assertEquals(0, amountOf("Malachite"));
        assertEquals(UNIT, amountOf("Copper"));
        put("Cassiterite", UNIT);
        heatTo(800);
        assertEquals(UNIT / 4 * 3, amountOf("Tin"));
    }

    @Test
    void airTurnsIronIntoSteel() {
        put("Iron", 2 * UNIT);
        heatTo(2100);
        assertEquals(2 * UNIT, amountOf("WroughtIron"));
        // A thousandth of a unit for each unit of energy.
        ceramic.blowAir(500);
        tick();
        assertEquals(UNIT / 2, amountOf("Steel"));
        assertEquals(3 * UNIT / 2, amountOf("WroughtIron"));
        assertEquals(0, amountOf("Air"));
    }

    @Test
    void airIsLostIfItIsTooColdForSteel() {
        put("Iron", UNIT);
        heatTo(2020);
        ceramic.blowAir(1000);
        tick();
        assertEquals(0, amountOf("Steel"));
        assertEquals(0, amountOf("Air"));
    }

    @Test
    void aFullCrucibleHasNoSpaceForAir() {
        put("WroughtIron", 16 * UNIT);
        heatTo(2100);
        ceramic.blowAir(1000);
        tick();
        assertEquals(0, amountOf("Steel"));
    }

    @Test
    void boilingMetalIsLost() {
        put("Zinc", UNIT);
        heatTo(material("Zinc").boilingPoint() - 1);
        assertEquals(List.of(), events.seen);
        heatTo(material("Zinc").boilingPoint());
        assertEquals(List.of("boil Zinc"), events.seen);
        assertTrue(ceramic.contents().isEmpty());
    }

    @Test
    void acidEatsCruciblesThatAreNotMadeForIt() {
        Material acid = MaterialCatalog.get().materials().stream()
                .filter(material -> material.hasTag("PROPERTIES.ACID") && material.boilingPoint() > ROOM && material.density() > 0.01)
                .findFirst().orElseThrow();
        put(acid.name(), UNIT);
        tick();
        assertEquals(List.of("dissolve"), events.seen);

        CrucibleProcess resistant = new CrucibleProcess(material("StainlessSteel"), true);
        resistant.beginTick();
        resistant.add(amounts(acid.name(), UNIT), ROOM);
        resistant.finishTick(ROOM, events);
        assertEquals(1, events.seen.size());
    }

    @Test
    void meltsItselfAboveItsLimit() {
        ceramic.setTemperature(2450);
        assertTrue(ceramic.isOverheating());
        ceramic.addHeat(7 * 51);
        tick();
        assertEquals(List.of("melt down 2501"), events.seen);
    }

    /** Amounts are large numbers. None of the conversions may leave the range of a long. */
    @Test
    void everyMaterialCanMeltAndSolidifyInAFullCrucible() {
        for (Material material : MaterialCatalog.get().materials()) {
            for (ProcessingStep step : List.of(ProcessingStep.SMELTING, ProcessingStep.SOLIDIFYING)) {
                assertDoesNotThrow(() -> MaterialUnits.convert(CrucibleProcess.CAPACITY, UNIT,
                        material.resultOf(step).amount(), MaterialUnits.Rounding.DOWN), material.name());
            }
        }
    }

    /** Puts something in as if it fell in from above. */
    private void put(String material, long amount) {
        ceramic.beginTick();
        assertTrue(ceramic.add(amounts(material, amount), ceramic.temperature()));
        ceramic.finishTick(ROOM, events);
    }

    /** Two ticks: things melt one tick after it got hot enough, and only then they mix. */
    private void heatTo(long temperature) {
        for (int i = 0; i < 3; i++) {
            ceramic.setTemperature(temperature);
            tick();
        }
    }

    private void tick() {
        ceramic.beginTick();
        ceramic.finishTick(ROOM, events);
    }

    private long amountOf(String material) {
        return ceramic.contents().amountOf(material(material));
    }

    private static List<MaterialAmount> amounts(String material, long amount) {
        return List.of(new MaterialAmount(material, amount));
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }
}
