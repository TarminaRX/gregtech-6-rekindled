package gregtech.machine.multiblock.structure;

import gregtech.machine.multiblock.PartRole;
import gregtech.machine.multiblock.PartRole.Port;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.structure.Outputs.Place;
import gregtech.machine.multiblock.structure.Outputs.Side;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares with what the original's own code asks for. The recording was made by calling {@code checkStructure2},
 * {@code isInsideStructure}, {@code doOutputItems} and {@code doOutputFluids} of all its main blocks in an empty world, in
 * each direction they can face, with a stand-in for {@code ITileEntityMultiBlockController.Util} that writes down each part.
 *
 * <p>Its lines, with places as x, y and z from the main block:
 * <pre>
 * machine  number, side it faces, 1 if working, lightning rods on top
 * part     place, numbers that are allowed, designs (several if random), lowest 8 bits of the mode
 * air      place
 * box      lowest place, highest place, how many places are inside
 * items    places with the side they are filled from. The machine is the one of the lines before
 * fluids   the same for most fluids
 * fluid    names, and the same for these
 * choice   number, how many of each part were in the places with a choice, whether that formed
 * </pre>
 */
class OriginalStructuresTest {
    /** The bits of a mode, which each forbid something. */
    private static final Port[] PORTS = {Port.ENERGY_OUT, Port.ENERGY_IN, Port.FLUID_OUT, Port.FLUID_IN, Port.ITEM_OUT, Port.ITEM_IN,
            Port.LOGISTICS, Port.CRUCIBLE};

    private record Spot(int right, int up, int back) {}

    /** {@code what} is a part without its design, or air. */
    private record Asked(Object what, Set<Integer> designs) {}

    private record Machine(int number, Front front, boolean working, int rods, Map<Spot, Asked> cells, List<Integer> box, List<String[]> outputs) {
        Spot spot(String[] line, int start) {
            int x = Integer.parseInt(line[start]);
            int z = Integer.parseInt(line[start + 2]);
            return new Spot(front.right(x, z), Integer.parseInt(line[start + 1]), front.back(x, z));
        }

        @Override
        public String toString() {
            return number + " facing " + front + (working ? ", working" : "") + ", rods: " + rods;
        }
    }

    private static final List<Machine> MACHINES = new ArrayList<>();
    private static final List<String[]> CHOICES = new ArrayList<>();

    @BeforeAll
    static void read() throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new GZIPInputStream(
                OriginalStructuresTest.class.getResourceAsStream("/gregtech/multiblock/original-structures.txt.gz")), StandardCharsets.UTF_8))) {
            Machine machine = null;
            for (String text; (text = reader.readLine()) != null; ) {
                String[] line = text.split(" ");
                switch (line[0]) {
                    case "machine" -> MACHINES.add(machine = new Machine(Integer.parseInt(line[1]), Front.values()[Integer.parseInt(line[2])],
                            line[3].equals("1"), Integer.parseInt(line[4]), new HashMap<>(), new ArrayList<>(), new ArrayList<>()));
                    case "part" -> machine.cells.put(machine.spot(line, 1),
                            new Asked(List.of(numbers(line[4]), role(Integer.parseInt(line[6]))), numbers(line[5])));
                    case "air" -> machine.cells.put(machine.spot(line, 1), new Asked("air", Set.of()));
                    case "box" -> Arrays.stream(line).skip(1).map(Integer::valueOf).forEach(machine.box::add);
                    case "items", "fluids", "fluid" -> machine.outputs.add(line);
                    case "choice" -> CHOICES.add(line);
                    default -> throw new IllegalStateException(text);
                }
            }
        }
    }

    private static Set<Integer> numbers(String text) {
        return Arrays.stream(text.split(",")).map(Integer::valueOf).collect(Collectors.toSet());
    }

    private static PartRole role(int mode) {
        Set<Port> ports = EnumSet.noneOf(Port.class);
        for (int bit = 0; bit < PORTS.length; bit++) if ((mode & 1 << bit) == 0) ports.add(PORTS[bit]);
        return new PartRole(ports);
    }

    @Test
    void structuresAreThoseOfTheOriginal() {
        for (Machine machine : MACHINES) {
            Structure structure = machine.number == 17998 ? Structures.lightningRod(machine.rods)
                    : Structures.of(machine.number, machine.front, machine.working);
            Map<Spot, Asked> ours = new HashMap<>();
            for (Structure.Cell cell : structure.cells()) {
                ours.put(new Spot(cell.right(), cell.up(), cell.back()), switch (cell.content()) {
                    case Structure.Part part -> new Asked(List.of(part.numbers(), part.role()), Set.of(part.design()));
                    case Structure.Air air -> new Asked("air", Set.of());
                });
            }
            assertEquals(machine.cells.keySet(), ours.keySet(), machine::toString);
            machine.cells.forEach((spot, asked) -> {
                assertEquals(asked.what, ours.get(spot).what, () -> machine + " at " + spot);
                assertTrue(asked.designs.containsAll(ours.get(spot).designs), () -> machine + " at " + spot + ": " + asked + ", not " + ours.get(spot));
            });
        }
    }

    @Test
    void allMainBlocksAreCovered() {
        Set<Integer> recorded = MACHINES.stream().map(Machine::number).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(73, recorded.size()); // As many as in reference/machines.json.
        for (int number = 17000; number < 18000; number++) {
            int mainBlock = number;
            if (recorded.contains(number)) assertTrue(!Structures.of(number).cells().isEmpty());
            else assertThrows(IllegalArgumentException.class, () -> Structures.of(mainBlock));
        }
    }

    @Test
    void theSamePlacesBelongToAMachine() {
        for (Machine machine : MACHINES) {
            Set<Spot> ours = new HashSet<>();
            List<Box> boxes = machine.number == 17998 ? Box.lightningRod(machine.rods) : List.of(Box.of(machine.number, machine.front));
            for (Box box : boxes) box.forEach((right, up, back) -> ours.add(new Spot(right, up, back)));
            assertEquals(machine.box.get(6), ours.size(), machine::toString);
            List<int[]> places = ours.stream().map(spot -> new int[] {machine.front.x(spot.right, spot.back), spot.up, machine.front.z(spot.right, spot.back)}).toList();
            for (int axis = 0; axis < 3; axis++) {
                int index = axis;
                assertEquals(machine.box.get(axis), places.stream().mapToInt(place -> place[index]).min().orElseThrow(), machine::toString);
                assertEquals(machine.box.get(axis + 3), places.stream().mapToInt(place -> place[index]).max().orElseThrow(), machine::toString);
            }
        }
    }

    @Test
    void outputsGoWhereTheyWent() {
        int checked = 0;
        for (Machine machine : MACHINES) {
            for (String[] line : machine.outputs) {
                List<String> fluids = line[0].equals("fluid") ? List.of(line[1].split(",")) : List.of("water");
                List<Place> places = places(machine, line, line[0].equals("fluid") ? 2 : 1);
                for (String fluid : fluids) {
                    assertEquals(places, line[0].equals("items") ? Outputs.items(machine.number) : Outputs.fluids(machine.number, machine.front, fluid),
                            () -> machine + ": " + String.join(" ", line));
                    checked++;
                }
            }
        }
        assertTrue(checked > 200, "Only " + checked);
    }

    private static List<Place> places(Machine machine, String[] line, int start) {
        List<Place> places = new ArrayList<>();
        for (int i = start; i + 3 < line.length; i += 4) {
            Spot spot = machine.spot(line, i);
            Front side = Front.values()[Integer.parseInt(line[i + 3].replace(",", ""))];
            places.add(new Place(spot.right, spot.up, spot.back, side == Front.UP ? Side.TOP : side == machine.front ? Side.FRONT : Side.BACK));
        }
        return places;
    }

    @Test
    void choicesAreJudgedAlike() {
        assertEquals(1600, CHOICES.size());
        for (String[] line : CHOICES) {
            Map<Integer, Integer> counts = Arrays.stream(line[2].split(",")).map(count -> count.split("="))
                    .collect(Collectors.toMap(count -> Integer.valueOf(count[0]), count -> Integer.valueOf(count[1])));
            assertEquals(Boolean.valueOf(line[3]), Structures.fits(Integer.parseInt(line[1]), counts), () -> String.join(" ", line));
        }
    }
}
