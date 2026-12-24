package gregexport.data;

import gregapi.block.multitileentity.MultiTileEntityClassContainer;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.util.ST;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Writes machines.json: everything registered as a MultiTileEntity, which includes pipes, wires and decorations. */
public final class MachineExporter {
	private MachineExporter() {}

	public static void export(OutputFolder output) throws IOException {
		List<Json.Fields> records = new ArrayList<>();
		for (MultiTileEntityRegistry registry : registriesByName().values())
			for (MultiTileEntityClassContainer machine : new TreeMap<>(registry.mRegistry).values()) records.add(describe(registry, machine));
		output.writeArray("machines.json", records);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, MultiTileEntityRegistry> registriesByName() {
		return new TreeMap<>((Map<String, MultiTileEntityRegistry>)PrivateFields.read(MultiTileEntityRegistry.class, null, "NAMED_REGISTRIES"));
	}

	private static Json.Fields describe(MultiTileEntityRegistry registry, MultiTileEntityClassContainer machine) {
		return Json.fields()
			.with("id", machine.mID)
			.with("registry", registry.mNameInternal)
			.with("displayName", registry.getLocal(machine.mID))
			.with("class", machine.mClass.getName())
			.with("block", machine.mBlock == null ? null : ST.regName(machine.mBlock))
			.with("blockMeta", machine.mBlockMetaData)
			.with("stackSize", machine.mStackSize)
			.with("creativeTab", machine.mCreativeTabID)
			.with("hidden", machine.mHidden)
			.with("parameters", NbtText.write(machine.mParameters));
	}
}
