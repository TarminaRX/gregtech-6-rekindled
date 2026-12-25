package gregtech.bee;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.recipe.ReferenceRecipes;

import java.util.List;

/** What the exporter recorded of the original's bumblebees. */
final class BeeSamples {
    private static final List<JsonObject> ALL =
            ReferenceRecipes.stream(ReferenceRecipes.read("bee-samples.json.gz").getAsJsonArray()).map(JsonElement::getAsJsonObject).toList();

    private BeeSamples() {}

    static List<JsonObject> of(String kind) {
        return ALL.stream().filter(sample -> sample.get("sample").getAsString().equals(kind)).toList();
    }

    static List<Integer> numbers(JsonObject sample, String key) {
        return List.of(sample.get(key).getAsString().split(" ")).stream().map(Integer::valueOf).toList();
    }

    static BeeStage stage(int number) {
        return List.of(BeeStage.values()).stream().filter(stage -> stage.number() == number % 10).findFirst().orElseThrow();
    }

    static BeeKind kind(int number) {
        return BeeKind.of(number / 10 * 10);
    }

    /** In the order of the exporter. */
    static String text(Genes genes) {
        StringBuilder text = new StringBuilder();
        for (Object number : List.of(genes.humidityMin(), genes.humidityMax(), genes.temperatureMin(), genes.temperatureMax(), genes.offspring(),
                genes.aggressiveness(), genes.workForce(), genes.lifeSpan())) text.append(number).append(' ');
        for (boolean value : new boolean[] {genes.rainproof(), genes.stormproof(), genes.dayActive(), genes.nightActive(), genes.outsideActive(), genes.insideActive()}) {
            text.append(value ? '1' : '0');
        }
        return text.toString();
    }

    static Genes genes(String text) {
        String[] parts = text.split(" ");
        boolean[] bits = new boolean[6];
        for (int i = 0; i < bits.length; i++) bits[i] = parts[8].charAt(i) == '1';
        return new Genes(Float.parseFloat(parts[0]), Float.parseFloat(parts[1]), Long.parseLong(parts[2]), Long.parseLong(parts[3]), Integer.parseInt(parts[4]),
                Integer.parseInt(parts[5]), Integer.parseInt(parts[6]), Integer.parseInt(parts[7]), bits[0], bits[1], bits[2], bits[3], bits[4], bits[5]);
    }
}
