package gregtech.machine.reactor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.machine.reactor.ReactorProcess.Neighbour;
import gregtech.machine.reactor.ReactorProcess.Side;
import gregtech.recipe.ReferenceRecipes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the reactors that {@code ReactorSamples} in the exporter has recorded with the original's own code, and compares every tick. */
class ReactorSamplesTest {
    private record Core(int x, int z, ReactorProcess process) {}

    private int meltdowns;

    @Test
    void everyTickIsLikeInTheOriginal() {
        List<JsonObject> samples = ReferenceRecipes.readMatching("reactor-samples.json.gz", sample -> true);
        assertEquals(90, samples.size());
        for (int i = 0; i < samples.size(); i++) replay(samples.get(i), "Sample " + i);
        assertTrue(meltdowns >= 20, "Only " + meltdowns + " reactors melted down");
    }

    private void replay(JsonObject sample, String name) {
        List<Core> cores = new ArrayList<>();
        for (JsonElement element : sample.getAsJsonArray("cores")) cores.add(core(element.getAsJsonObject()));
        List<JsonElement> ticks = sample.getAsJsonArray("ticks").asList();
        boolean isFlowing = sample.get("flowing").getAsBoolean();
        long start = sample.get("start").getAsLong();
        for (int tick = 0; tick < ticks.size(); tick++) {
            for (JsonElement element : sample.getAsJsonArray("changes")) change(element.getAsJsonObject(), tick, cores);
            for (int i = 0; isFlowing && i < cores.size(); i++) {
                Coolant coolant = Coolant.of(sample.getAsJsonArray("cores").get(i).getAsJsonObject().get("coolant").getAsString());
                cores.get(i).process.setCoolant(coolant, ReactorProcess.TANK_CAPACITY);
                cores.get(i).process.setHot(null, 0);
            }
            for (Core core : cores) core.process.sendNeutrons(start + tick, side -> neighbour(cores, core, side));
            for (Core core : cores) if (core.process.react(start + tick)) meltdowns++;
            StringJoiner state = new StringJoiner(" | ");
            for (Core core : cores) state.add(stateOf(core.process));
            assertEquals(ticks.get(tick).getAsString(), state.toString(), name + ", tick " + tick);
        }
    }

    private static Core core(JsonObject sample) {
        ReactorProcess process = new ReactorProcess(sample.get("size").getAsInt() == 1 ? 1 : 4, RodTypes::get);
        process.setStopped(sample.get("stopped").getAsBoolean());
        process.setMode(sample.get("mode").getAsInt());
        process.setCoolant(Coolant.of(sample.get("coolant").getAsString()), sample.get("amount").getAsLong());
        for (int slot = 0; slot < process.slots(); slot++) process.setRod(slot, rod(sample.getAsJsonArray("rods").get(slot)));
        return new Core(sample.get("x").getAsInt(), sample.get("z").getAsInt(), process);
    }

    private static Rod rod(JsonElement sample) {
        if (sample.isJsonNull()) return null;
        JsonObject rod = sample.getAsJsonObject();
        return new Rod(RodTypes.get(rod.get("id").getAsInt()), new RodState(rod.get("durability").getAsLong(), 0, 0));
    }

    private static void change(JsonObject change, int tick, List<Core> cores) {
        if (change.get("tick").getAsInt() != tick) return;
        ReactorProcess process = cores.get(change.get("core").getAsInt()).process;
        if (change.has("stopped")) process.setStopped(change.get("stopped").getAsBoolean());
        if (change.has("mode")) process.setMode(change.get("mode").getAsInt());
        if (change.has("slot")) process.setRod(change.get("slot").getAsInt(), rod(change.get("rod")));
    }

    private static Neighbour neighbour(List<Core> cores, Core core, Side side) {
        int x = core.x + (side == Side.EAST ? 1 : side == Side.WEST ? -1 : 0);
        int z = core.z + (side == Side.SOUTH ? 1 : side == Side.NORTH ? -1 : 0);
        Side touched = switch (side) {
            case NORTH -> Side.SOUTH;
            case SOUTH -> Side.NORTH;
            case WEST -> Side.EAST;
            case EAST -> Side.WEST;
        };
        return cores.stream().filter(other -> other.x == x && other.z == z).findFirst().map(other -> new Neighbour(other.process, touched)).orElse(null);
    }

    private static String stateOf(ReactorProcess process) {
        StringJoiner state = new StringJoiner(" ");
        for (int neutrons : process.savedNeutrons()) state.add(Integer.toString(neutrons));
        for (int neutrons : process.savedLastNeutrons()) state.add(Integer.toString(neutrons));
        state.add(Long.toString(process.energy())).add(Long.toString(process.heatOfLastTick())).add(process.isRunning() ? "1" : "0");
        state.add(process.coolant() == null ? "-" : process.coolant().fluid()).add(Long.toString(process.coolantAmount()));
        state.add(process.hotFluid() == null ? "-" : process.hotFluid()).add(Long.toString(process.hotAmount()));
        for (int slot = 0; slot < process.slots(); slot++) {
            Rod rod = process.rod(slot);
            state.add(rod == null ? "-" : rod.type().number() + ":" + rod.state().durability() + ":" + rod.state().moderation() + ":" + rod.state().lastModeration());
        }
        return state.toString();
    }
}
