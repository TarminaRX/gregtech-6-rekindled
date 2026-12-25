package gregtech.bee;

import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lives in bumbliaries, tick by tick and slot by slot like those that the original's own code played through. */
class HiveProcessTest {
    /** @param comb null for bees, and then everything else is not */
    private record Stack(int count, @Nullable Comb comb, @Nullable BeeKind kind, @Nullable BeeStage stage, @Nullable Genes genes) {
        static final Stack EMPTY = new Stack(0, null, null, null, null);

        static Stack read(String text) {
            if (text.equals("-")) return EMPTY;
            String[] parts = text.split("/");
            int number = Integer.parseInt(parts[0].substring(0, parts[0].indexOf('*')));
            return new Stack(Integer.parseInt(parts[0].substring(parts[0].indexOf('*') + 1)), null, BeeSamples.kind(number), BeeSamples.stage(number),
                    parts.length > 1 ? BeeSamples.genes(parts[1]) : null);
        }

        @Override
        public String toString() {
            if (count == 0) return "-";
            if (comb != null) return "c" + comb.number() + "*" + count;
            return kind.number(stage) + "*" + count + (genes == null ? "" : "/" + BeeSamples.text(genes));
        }
    }

    private static final class Stacks implements HiveProcess.Stacks<Stack> {
        @Override public boolean isEmpty(Stack stack) {return stack.count == 0;}
        @Override public Stack empty() {return Stack.EMPTY;}
        @Override public int count(Stack stack) {return stack.count;}
        @Override public Stack withCount(Stack stack, int count) {return new Stack(count, stack.comb, stack.kind, stack.stage, stack.genes);}
        @Override public BeeKind kind(Stack stack) {return stack.kind;}
        @Override public BeeStage stage(Stack stack) {return stack.stage;}
        @Override public Stack withStage(Stack stack, BeeStage stage) {return new Stack(stack.count, null, stack.kind, stage, stack.genes);}
        @Override public Genes genes(Stack stack) {return stack.genes;}
        @Override public Stack withGenes(Stack stack, Genes genes) {return new Stack(stack.count, null, stack.kind, stack.stage, genes);}
        @Override public Stack bee(BeeKind kind, BeeStage stage, Genes genes) {return new Stack(1, null, kind, stage, genes);}
        @Override public Stack comb(Comb comb) {return new Stack(1, comb, null, null, null);}

        @Override
        public boolean fitTogether(Stack present, Stack added) {
            return withCount(present, 1).equals(withCount(added, 1)) && present.count + added.count <= 64;
        }
    }

    private static final class Weather implements HiveProcess.Surroundings {
        private final JsonObject sample;
        private int tick;
        private int stings;

        Weather(JsonObject sample) {
            this.sample = sample;
        }

        @Override public boolean seesSky() {return sample.get("sky").getAsBoolean();}
        @Override public long temperature() {return sample.get("temperature").getAsLong();}
        @Override public float humidity() {return sample.get("rainfall").getAsFloat();}
        @Override public boolean isRaining() {return tick / 700 % 3 == 0;}
        @Override public boolean isThundering() {return tick / 700 % 6 == 0;}
        @Override public boolean isDay() {return tick / 1500 % 2 == 0;}
        @Override public void sting(BeeKind queen) {stings++;}

        /** Only decides in which order to look, which takes random numbers, and finds something at once or not at all. */
        @Override
        public boolean finds(BeeFamily family, int range, Random random) {
            assertEquals(sample.get("advanced").getAsBoolean() ? 1 : 3, range);
            for (int axis = 0; axis < 3; axis++) random.nextBoolean();
            if (family.likes() == BeeFamily.Likes.FLOWERS) random.nextBoolean();
            return sample.get("fed").getAsBoolean() && family.likes() != BeeFamily.Likes.MAGIC && family.likes() != BeeFamily.Likes.RESIN;
        }
    }

    @Test
    void everyLifeIsTheSame() {
        List<JsonObject> samples = BeeSamples.of("life");
        assertEquals(80, samples.size());
        int queens = 0;
        for (JsonObject sample : samples) queens += play(sample);
        assertTrue(queens > 250, queens + " queens");
    }

    private static int play(JsonObject sample) {
        HiveLayout layout = sample.get("advanced").getAsBoolean() ? HiveLayout.ADVANCED : HiveLayout.SIMPLE;
        Stack[] slots = new Stack[layout.slots()];
        Arrays.fill(slots, Stack.EMPTY);
        for (String entry : sample.get("start").getAsString().split(";")) {
            slots[Integer.parseInt(entry.substring(0, entry.indexOf('=')))] = Stack.read(entry.substring(entry.indexOf('=') + 1));
        }
        HiveProcess<Stack> process = new HiveProcess<>(layout, new Stacks(), new HiveProcess.Slots<>() {
            @Override
            public Stack get(int slot) {
                return slots[slot];
            }

            @Override
            public void set(int slot, Stack stack) {
                slots[slot] = stack;
            }
        });
        Weather weather = new Weather(sample);
        Random random = new Random(sample.get("seed").getAsLong());
        process.lookAround(weather);
        Stack[] before = slots.clone();
        List<String> log = new ArrayList<>();
        int stings = 0;
        int queens = 0;
        for (int tick = 0; tick < sample.get("ticks").getAsInt(); tick++) {
            weather.tick = tick;
            process.tick(sample.get("time").getAsInt() + tick, weather, random);
            String changes = changes(before, slots);
            if (process.hasEnded()) queens++;
            if (changes.isEmpty() && !process.hasEnded() && stings == weather.stings && tick % 1000 != 999) continue;
            stings = weather.stings;
            log.add(tick + "|" + process.life() + "|" + process.rest() + "|" + process.hasEnded() + "|" + stings + "|" + process.offspring().size() + "|" + changes);
            int entry = log.size() - 1;
            assertEquals(entry < sample.getAsJsonArray("log").size() ? sample.getAsJsonArray("log").get(entry).getAsString() : "the end", log.getLast(),
                    "Seed " + sample.get("seed"));
        }
        assertEquals(sample.getAsJsonArray("log").size(), log.size());
        assertEquals(sample.get("next").getAsInt(), random.nextInt(), "As many random numbers");
        return queens;
    }

    private static String changes(Stack[] before, Stack[] slots) {
        List<String> changes = new ArrayList<>();
        for (int slot = 0; slot < slots.length; slot++) {
            if (!slots[slot].equals(before[slot])) changes.add(slot + "=" + slots[slot]);
            before[slot] = slots[slot];
        }
        return String.join(";", changes);
    }

    @Test
    void disturbedPrincessesWait() {
        Stack[] slots = new Stack[HiveLayout.SIMPLE.slots()];
        Arrays.fill(slots, Stack.EMPTY);
        JsonObject sample = BeeSamples.of("life").getFirst();
        for (HiveLayout layout : List.of(HiveLayout.SIMPLE, HiveLayout.ADVANCED)) {
            Arrays.fill(slots, Stack.EMPTY);
            HiveProcess<Stack> process = new HiveProcess<>(layout, new Stacks(), new HiveProcess.Slots<>() {
                @Override
                public Stack get(int slot) {
                    return slots[slot];
                }

                @Override
                public void set(int slot, Stack stack) {
                    slots[slot] = stack;
                }
            });
            slots[layout.royal()] = Stack.read("1*1");
            slots[layout.drone()] = Stack.read("0*3");
            process.disturb();
            Weather weather = new Weather(sample);
            for (int tick = 1; tick < layout.disturbance(); tick++) process.tick(tick, weather, new Random(0));
            assertEquals(0, process.life());
            process.tick(1, weather, new Random(0));
            assertTrue(process.life() > 0 && process.hasQueen());
            assertEquals(1, slots[layout.drone()].count(), "Two go with her");
        }
    }
}
