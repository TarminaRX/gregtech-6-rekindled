package gregexport;

import gregexport.bees.BeeSamples;
import gregexport.books.BookExporter;
import gregexport.crucible.CrucibleExporter;
import gregexport.data.MachineExporter;
import gregexport.data.MaterialExporter;
import gregexport.data.NameExporter;
import gregexport.data.OreDictionaryExporter;
import gregexport.data.PrefixExporter;
import gregexport.drinks.DrinkExporter;
import gregexport.enchantments.EnchantmentExporter;
import gregexport.enchantments.ToolStatsExporter;
import gregexport.fluids.FluidExporter;
import gregexport.food.FoodExporter;
import gregexport.loot.LootExporter;
import gregexport.reactor.ReactorSamples;
import gregexport.tooltips.MaterialAliasExporter;
import gregexport.tooltips.MaterialOriginExporter;
import gregexport.tooltips.TooltipExporter;
import gregexport.worldgen.TreeSamples;
import gregexport.worldgen.WorldgenExporter;
import gregexport.worldgen.WorldgenSamples;
import gregexport.worldgen.DungeonSamples;
import gregexport.recipes.CraftingExporter;
import gregexport.recipes.RecipeMapExporter;
import gregexport.recipes.SmeltingExporter;

import java.io.File;

/** Loads the original mod, writes its data to the folder in the system property "gregexport.output", then exits. */
public final class ExportMain {
	private ExportMain() {}

	public static void main(String[] arguments) {
		int exitCode = 1;
		try {
			GameLoader.loadEverything();
			OutputFolder output = new OutputFolder(new File(System.getProperty("gregexport.output")));
			PrefixExporter.export(output);
			NameExporter.export(output);
			OreDictionaryExporter.export(output);
			MachineExporter.export(output);
			CraftingExporter.export(output);
			SmeltingExporter.export(output);
			RecipeMapExporter.export(output).write(output);
			MaterialExporter.export(output);
			SummaryWriter.write(output);
			CrucibleExporter.export(output);
			FluidExporter.export(output);
			DrinkExporter.export(output);
			BookExporter.export(output);
			LootExporter.export(output);
			RecipeMapExporter.exportSettings(output);
			FoodExporter.export(output);
			ReactorSamples.export(output);
			BeeSamples.export(output);
			EnchantmentExporter.export(output);
			ToolStatsExporter.export(output);
			TooltipExporter.export(output);
			MaterialOriginExporter.export(output);
			MaterialAliasExporter.export(output);
			// Last, so that it cannot change any of the other files.
			WorldgenExporter.export(output);
			TreeSamples.export(output);
			WorldgenSamples.export(output);
			DungeonSamples.export(output);
			exitCode = 0;
		} catch (Throwable error) {
			error.printStackTrace();
		}
		// Mods leave threads running, so the process has to be ended explicitly.
		cpw.mods.fml.common.FMLCommonHandler.instance().exitJava(exitCode, true);
	}
}
