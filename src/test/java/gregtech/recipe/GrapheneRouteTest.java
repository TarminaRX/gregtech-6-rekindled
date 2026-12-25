package gregtech.recipe;

import gregtech.registry.GTTrees;
import gregtech.registry.OldItems;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The three things that keep the player of {@link ElectricAgeRouteTest} from making graphene, and what it is good for. All of
 * them take noble gases out of the air, for which there is no machine yet.
 */
@Timeout(600)
@ExtendWith(EphemeralTestServerProvider.class)
class GrapheneRouteTest {
    private final SurvivalRouteTest player = new SurvivalRouteTest();

    @Test
    void nobleGasesLeadToGraphene(MinecraftServer server) {
        player.startWithFirstMachines(server);
        player.owned.add(GTTrees.RUBBER_RESIN.get());
        player.canSpin = true;
        player.canElectrify = true;
        // Emitters of krypton and xenon, and a crystal processor, whose socket takes neon.
        for (int part : List.of(11004, 11005, 30504)) player.owned.addAll(OldItems.find(OldItems.TECHNOLOGICAL, part));
        player.runAndCraftEverything(server);
        assertEquals(Set.of("lv", "mv", "hv", "ev", "iv"), made("nanoscale_fabricator/"));
        assertTrue(made("plate/").contains("graphene") && made("wire_gt01/").contains("graphene"));
        for (String kind : List.of("motor", "pump", "conveyor", "piston", "robot_arm", "emitter", "sensor")) {
            assertTrue(made("component/" + kind + "/").contains("luv"), kind);
        }
    }

    private Set<String> made(String folder) {
        String start = "gregtech:" + folder;
        return player.owned.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).filter(id -> id.startsWith(start))
                .map(id -> id.substring(start.length())).collect(Collectors.toCollection(TreeSet::new));
    }
}
