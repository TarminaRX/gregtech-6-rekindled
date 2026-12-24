package gregexport.worldgen;

import gregapi.block.prefixblock.PrefixBlock;
import gregapi.data.CS.BlocksGT;
import gregapi.oredict.OreDictMaterial;
import gregapi.worldgen.StoneLayer;
import gregapi.worldgen.WorldgenObject;
import gregapi.worldgen.WorldgenOresSmall;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.Stacks;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Writes small-ore-drops.json.gz: what small ores in stone drop at a few places, which decide the result. */
final class SmallOreDropSamples {
	private SmallOreDropSamples() {}

	private static final int[][] PLACES = {{0, 40, 0}, {100, 12, -37}, {-5000, 77, 123}, {31, 5, 8}, {7, 63, 900}};
	private static final int[] FORTUNES = {0, 1, 3};

	static void export(OutputFolder output, Collection<WorldgenObject> generators) throws IOException {
		Set<OreDictMaterial> materials = new LinkedHashSet<>(StoneLayer.RANDOM_SMALL_GEM_ORES);
		for (WorldgenObject generator : generators) if (generator instanceof WorldgenOresSmall && generator.mEnabled) materials.add(((WorldgenOresSmall)generator).mMaterial);

		PrefixBlock block = (PrefixBlock)BlocksGT.oreSmall;
		SampleWorld world = SampleWorld.create(0, 0, null);
		List<Json.Fields> samples = new ArrayList<>();
		for (OreDictMaterial material : materials) for (int[] place : PLACES) for (int fortune : FORTUNES) for (int silkTouch = 0; silkTouch < 2; silkTouch++) {
			List<ItemStack> drops = block.mDrops.getDrops(block, world, place[0], place[1], place[2], material.mID, null, fortune, silkTouch == 1);
			samples.add(Json.fields()
				.with("material", material.mNameInternal)
				.with("x", place[0]).with("y", place[1]).with("z", place[2])
				.with("fortune", fortune)
				.with("silkTouch", silkTouch == 1)
				.with("drops", Stacks.describeAll(drops.toArray(new ItemStack[0]))));
		}
		output.writeArray("small-ore-drops.json.gz", samples);
	}
}
