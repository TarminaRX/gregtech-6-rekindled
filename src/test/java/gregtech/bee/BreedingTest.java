package gregtech.bee;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Genes, crossings and mutations, compared with what the original's own code made of the same seeds. */
class BreedingTest {
    @Test
    void wildBeesHaveTheSameGenes() {
        List<JsonObject> samples = BeeSamples.of("wild");
        assertEquals(600, samples.size());
        for (JsonObject sample : samples) {
            Genes.Home home = new Genes.Home(sample.get("temperature").getAsLong(), sample.get("rainfall").getAsFloat(),
                    sample.get("sky").getAsBoolean(), sample.get("day").getAsBoolean(), sample.get("night").getAsBoolean());
            assertEquals(sample.get("genes").getAsString(), BeeSamples.text(Genes.wild(home, new Random(sample.get("seed").getAsLong()))), sample.toString());
        }
    }

    @Test
    void childrenInheritTheSameGenes() {
        List<JsonObject> samples = BeeSamples.of("child");
        assertEquals(600, samples.size());
        for (JsonObject sample : samples) {
            Genes child = Genes.child(BeeSamples.genes(sample.get("princess").getAsString()), BeeSamples.genes(sample.get("drone").getAsString()),
                    new Random(sample.get("seed").getAsLong()));
            assertEquals(sample.get("genes").getAsString(), BeeSamples.text(child), sample.toString());
        }
    }

    @Test
    void everyPairHasTheSameChildren() {
        List<JsonObject> samples = BeeSamples.of("combinations");
        assertEquals(BeeKind.all().size(), samples.size());
        int crossed = 0;
        for (JsonObject sample : samples) {
            BeeKind first = BeeKind.of(sample.get("kind").getAsInt());
            List<Integer> children = new ArrayList<>();
            for (BeeKind second : BeeKind.all()) {
                BeeKind child = Breeding.combine(first, second);
                children.add(child.number(BeeStage.DRONE));
                children.add(child.number(BeeStage.PRINCESS));
                if (child != first) crossed++;
            }
            assertEquals(BeeSamples.numbers(sample, "children"), children, first.englishName());
        }
        assertEquals(2 * 10, crossed);
    }

    @Test
    void stagesMutationsAndProductsAreTheSame() {
        List<JsonObject> samples = BeeSamples.of("kind");
        assertEquals(80, samples.size());
        for (JsonObject sample : samples) {
            BeeKind kind = BeeKind.of(sample.get("kind").getAsInt());
            List<Integer> scanned = new ArrayList<>();
            List<Integer> dead = new ArrayList<>();
            List<Integer> crowned = new ArrayList<>();
            List<Integer> mutated = new ArrayList<>();
            for (BeeStage stage : BeeStage.values()) {
                scanned.add(kind.number(stage.scanned()));
                dead.add(kind.number(stage.as(BeeStage.DEAD)));
                crowned.add(kind.number(stage.as(BeeStage.QUEEN)));
                for (int seed = 0; seed < 4; seed++) mutated.add(Breeding.mutate(kind, new Random(seed)).number(stage));
            }
            assertEquals(BeeSamples.numbers(sample, "scanned"), scanned);
            assertEquals(BeeSamples.numbers(sample, "dead"), dead);
            assertEquals(BeeSamples.numbers(sample, "crowned"), crowned);
            assertEquals(BeeSamples.numbers(sample, "mutated"), mutated);
            assertEquals(sample.get("mutationChance").getAsInt(), Breeding.mutationChance(kind));
            assertEquals(sample.get("productChance").getAsInt(), Breeding.productChance(kind));
            assertEquals(sample.get("product").getAsInt(), kind.family().comb().number());
        }
    }
}
