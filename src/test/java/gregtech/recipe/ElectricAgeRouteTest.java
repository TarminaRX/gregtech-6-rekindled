package gregtech.recipe;

import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTTrees;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Follows the way from ores and a rubber tree into the age of electricity, with the player of {@link SurvivalRouteTest}. */
@Timeout(600)
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricAgeRouteTest {
    private static final List<String> VOLTAGES = List.of("lv", "mv", "hv", "ev", "iv");

    private final SurvivalRouteTest player = new SurvivalRouteTest();

    @Test
    void oresAndARubberTreeLeadToElectricity(MinecraftServer server) {
        player.startWithFirstMachines(server);
        player.owned.add(GTTrees.RUBBER_RESIN.get());
        player.canSpin = true;
        player.canElectrify = true;
        player.runAndCraftEverything(server);

        assertEquals(Set.of("basic", "good", "advanced", "elite", "master", "ultimate", "magic", "enderium", "signalum"), made("circuit"));
        for (String machine : List.of("dynamo/electric", "motor/electric", "magnet/electric", "electrolyzer", "canning_machine", "injector",
                "electric_mixer", "electric_loom", "electric_sifter", "slicer", "lightning_processor")) {
            assertTrue(made(machine).containsAll(VOLTAGES), machine);
        }
        for (String machine : List.of("laser_engraver", "laser_welder")) assertEquals(Set.of("t1", "t2", "t3", "t4", "t5"), made(machine), machine);
        assertEquals(5, made("polarizer").size());
        Set<String> boxes = Stream.concat(Stream.of("ulv"), VOLTAGES.stream()).collect(Collectors.toSet());
        assertTrue(made("battery_box").containsAll(boxes));
        assertTrue(made("large_battery_box").containsAll(boxes));
        for (String kind : List.of("motor", "pump", "conveyor", "piston", "robot_arm", "emitter", "sensor")) assertTrue(made("component/" + kind).containsAll(boxes), kind);
        for (String metal : List.of("aluminium", "titanium", "steel_galvanized", "steel_magnetic", "neodymium_magnetic", "rubber")) {
            assertEquals(Set.of(metal), made("plate").stream().filter(metal::equals).collect(Collectors.toSet()));
        }
        // Vents catch air, a tower splits it into neon, krypton and xenon, and fabricators make graphene with lasers of these.
        assertTrue(player.largeMachines().containsAll(Set.of("coke_oven", "distillation_tower", "cryo_distillation_tower")), player.largeMachines().toString());
        assertEquals(new TreeSet<>(VOLTAGES), made("nanoscale_fabricator"));
        assertTrue(made("plate").contains("graphene") && made("wire_gt01").contains("graphene"));
        for (String kind : List.of("motor", "pump", "conveyor", "piston", "robot_arm", "emitter", "sensor")) assertTrue(made("component/" + kind).contains("luv"), kind);
        Set<String> large = GTMultiblocks.largeMachines().stream().map(machine -> machine.getId().getPath().replace("multiblock/", "")).collect(Collectors.toSet());
        assertTrue(player.largeMachines().containsAll(large), player.largeMachines().toString());
    }

    private Set<String> made(String kind) {
        String folder = "gregtech:" + kind + "/";
        return player.owned.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).filter(id -> id.startsWith(folder))
                .map(id -> id.substring(folder.length())).collect(Collectors.toCollection(TreeSet::new));
    }
}
