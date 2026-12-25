package gregexport.tooltips;

import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.common.registry.GameRegistry;
import gregapi.block.prefixblock.PrefixBlock;
import gregapi.data.LH;
import gregapi.data.FL;
import gregapi.item.ItemFluidDisplay;
import gregapi.item.prefixitem.PrefixItem;
import gregapi.oredict.OreDictMaterial;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes material-tooltips.json.gz: the tooltip that the original shows for every material item, every block of a
 * material and every fluid, with F3+H on, as the client would build it. Also what furnaces, beacons and crafting grids
 * make of each item, since those feed the tooltip as well.
 *
 * <p>Many lines repeat, so the file starts with every distinct line once, and the records give their positions in it.
 * Ores in the grounds of other mods are left out; they only differ in blast resistance.
 *
 * <p>The client's tooltip handler runs as {@link OriginalHandler}. Vanilla's own tooltip code does not exist on a
 * server, so what blocks of a material add to it themselves is rebuilt here from the same fields, as
 * {@code PrefixBlockItem.addInformation} does.
 */
public final class TooltipExporter {
	/** Only the handler's renamings of items of other mods look at the name, so it does not matter here. */
	private static final String NAME = "";

	/** The first part of ore grounds that only exist with another mod, as in "gt.meta.ore.small.bop.limestone". */
	private static final Set<String> GROUNDS_OF_OTHER_MODS = new HashSet<>(Arrays.asList("bop", "bp", "chisel", "eb", "etfu", "gasu", "hbm", "min", "pfaa", "pr", "rc", "sc2", "ub"));

	private static final Map<String, Integer> LINES = new LinkedHashMap<>();

	private TooltipExporter() {}

	public static void export(OutputFolder output) throws Exception {
		OriginalHandler client = OriginalHandler.load();
		List<Json.Fields> records = new ArrayList<>();
		items(client, records);
		blocks(client, records);
		fluids(client, records);
		output.writeObjectWithArray("material-tooltips.json.gz", Json.fields().with("lines", new ArrayList<>(LINES.keySet())), "tooltips", records);
	}

	private static void items(OriginalHandler client, List<Json.Fields> records) {
		Map<String, PrefixItem> items = new TreeMap<>();
		for (Object item : GameData.getItemRegistry()) if (item instanceof PrefixItem) items.put(GameData.getItemRegistry().func_148750_c(item), (PrefixItem)item);
		for (Map.Entry<String, PrefixItem> entry : items.entrySet()) {
			PrefixItem item = entry.getValue();
			for (int meta = 0; meta < item.mMaterialList.length; meta++) {
				OreDictMaterial material = item.mMaterialList[meta];
				if (!item.mPrefix.isGeneratingItem(material)) continue;
				ItemStack stack = ST.make(item, 1, meta);
				if (ST.meta_(stack) != meta) continue;
				List<String> lines = new ArrayList<>();
				lines.add(NAME);
				records.add(Json.fields().with("kind", "item").with("item", entry.getKey()).with("prefix", item.mPrefix.mNameInternal).with("material", material.mNameInternal)
					.with("lines", event(client, stack, lines))
					.withOptional("fuel", fuel(stack))
					.withOptional("beacon", item.isBeaconPayment(stack) ? Boolean.TRUE : null)
					.withOptional("container", container(item, stack)));
			}
		}
	}

	private static void blocks(OriginalHandler client, List<Json.Fields> records) {
		Map<String, PrefixBlock> blocks = new TreeMap<>();
		for (Object block : GameData.getBlockRegistry()) if (block instanceof PrefixBlock) blocks.put(GameData.getBlockRegistry().func_148750_c(block), (PrefixBlock)block);
		for (Map.Entry<String, PrefixBlock> entry : blocks.entrySet()) {
			PrefixBlock block = entry.getValue();
			Item item = ST.item(block);
			if (item == null || block.mPrefix == null || ofOtherMod(entry.getKey())) continue;
			for (int meta = 0; meta < block.mMaterialList.length; meta++) {
				OreDictMaterial material = block.mMaterialList[meta];
				if (!block.mPrefix.isGeneratingItem(material)) continue;
				ItemStack stack = ST.make(item, 1, meta);
				List<String> lines = new ArrayList<>();
				lines.add(NAME);
				// PrefixBlockItem.addInformation, without Galacticraft.
				if (block.mSpawnProof) lines.add(LH.Chat.CYAN + LH.get(LH.TOOLTIP_SPAWNPROOF));
				if (block.mGravity) lines.add(LH.Chat.ORANGE + LH.get(LH.TOOLTIP_GRAVITY));
				lines.add(LH.getToolTipBlastResistance(block, block.mBaseResistance * (1 + block.getHarvestLevel(material.mToolQuality))));
				records.add(Json.fields().with("kind", "block").with("block", entry.getKey()).with("prefix", block.mPrefix.mNameInternal).with("material", material.mNameInternal)
					.with("lines", event(client, stack, lines))
					.withOptional("fuel", fuel(stack)));
			}
		}
	}

	/** A display item of a bucket of each fluid, and one of no amount, as in lists of recipes. */
	private static void fluids(OriginalHandler client, List<Json.Fields> records) {
		Map<Integer, Fluid> byId = new TreeMap<>();
		for (Fluid fluid : FluidRegistry.getRegisteredFluids().values()) byId.put(fluid.getID(), fluid);
		for (Fluid fluid : byId.values()) for (int amount : new int[] {0, 1000}) {
			ItemStack stack = FL.display(new FluidStack(fluid, amount), false, false);
			if (stack == null) continue;
			List<String> lines = new ArrayList<>();
			lines.add(NAME);
			((ItemFluidDisplay)ST.item(stack)).func_77624_a(stack, null, lines, true);
			records.add(Json.fields().with("kind", "fluid").with("fluid", fluid.getName()).with("amount", amount).with("lines", event(client, stack, lines)));
		}
	}

	/** Runs the client's handler, then leaves out the name in the first line and the colour reset that ends each other. */
	private static List<Integer> event(OriginalHandler client, ItemStack stack, List<String> lines) {
		client.run(new ItemTooltipEvent(stack, null, lines, true));
		List<Integer> result = new ArrayList<>();
		for (int i = 1; i < lines.size(); i++) {
			String line = lines.get(i);
			if (line.endsWith(LH.Chat.RESET_TOOLTIP)) line = line.substring(0, line.length() - LH.Chat.RESET_TOOLTIP.length());
			Integer position = LINES.get(line);
			if (position == null) LINES.put(line, position = LINES.size());
			result.add(position);
		}
		return result;
	}

	private static boolean ofOtherMod(String block) {
		String[] parts = block.split("\\.");
		return block.startsWith("gregtech:gt.meta.ore.") && parts.length > 5 && GROUNDS_OF_OTHER_MODS.contains(parts[4]);
	}

	private static Integer fuel(ItemStack stack) {
		int fuel = GameRegistry.getFuelValue(ST.amount(1, stack));
		return fuel > 0 ? fuel : null;
	}

	private static String container(PrefixItem item, ItemStack stack) {
		String sound = item.mCraftingSound;
		item.mCraftingSound = null;
		try {
			ItemStack container = item.getContainerItem(stack);
			return container == null ? null : ST.regName(container) + ":" + ST.meta_(container);
		} finally {
			item.mCraftingSound = sound;
		}
	}

}
