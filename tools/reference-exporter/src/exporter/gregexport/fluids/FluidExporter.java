package gregexport.fluids;

import gregapi.data.CS.FluidsGT;
import gregapi.fluid.FluidGT;
import gregapi.old.Textures;
import gregapi.oredict.OreDictMaterial;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.PrivateFields;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Writes all fluids to fluids.json, and which of them are a state of a material to material-fluids.json. */
public final class FluidExporter {
	private FluidExporter() {}

	public static void export(OutputFolder output) throws Exception {
		output.writeArray("fluids.json", fluids());
		output.writeArray("material-fluids.json", materialFluids());
	}

	private static List<Json.Fields> fluids() throws Exception {
		Map<Integer, Fluid> byId = new TreeMap<>();
		for (Fluid fluid : FluidRegistry.getRegisteredFluids().values()) byId.put(fluid.getID(), fluid);
		List<Json.Fields> records = new ArrayList<>();
		for (Fluid fluid : byId.values()) {
			FluidStack bucket = new FluidStack(fluid, 1000);
			boolean own = fluid instanceof FluidGT;
			records.add(Json.fields()
				.with("name", fluid.getName())
				.with("displayName", fluid.getLocalizedName(bucket))
				.with("ownedByGregTech", own)
				.with("gaseous", fluid.isGaseous(bucket))
				.with("temperature", fluid.getTemperature(bucket))
				.with("density", fluid.getDensity(bucket))
				.with("viscosity", fluid.getViscosity(bucket))
				.with("luminosity", fluid.getLuminosity(bucket))
				.with("color", fluid.getColor(bucket) & 0xFFFFFF)
				.withOptional("texture", own ? textureOf((FluidGT)fluid) : null)
				.with("tags", tagsOf(fluid.getName())));
		}
		return records;
	}

	/** Either "gregtech:fluids/name" or "gregtech:materialicons/SET/molten". */
	private static String textureOf(FluidGT fluid) throws Exception {
		if (fluid.mTexture instanceof Textures.BlockIcons.CustomIcon) return (String)PrivateFields.read(Textures.BlockIcons.CustomIcon.class, fluid.mTexture, "mIconName");
		return fluid.mTexture.toString();
	}

	/** The names of all sets that contain the fluid, such as SIMPLE, ACID or POWER_CONDUCTING. */
	private static List<String> tagsOf(String fluid) throws Exception {
		List<String> tags = new ArrayList<>();
		for (Field field : FluidsGT.class.getFields())
			if (Set.class.isAssignableFrom(field.getType()) && ((Set<?>)field.get(null)).contains(fluid)) tags.add(field.getName());
		return tags;
	}

	private static List<Json.Fields> materialFluids() {
		Map<String, OreDictMaterial> materials = new TreeMap<>();
		// The others only matter with another mod and are missing from materials.json as well.
		for (OreDictMaterial material : OreDictMaterial.MATERIAL_MAP.values()) if (material.mID >= 0) materials.put(material.mNameInternal, material);
		List<Json.Fields> records = new ArrayList<>();
		for (OreDictMaterial material : materials.values()) {
			if (material.mLiquid == null && material.mGas == null && material.mPlasma == null) continue;
			records.add(Json.fields().with("material", material.mNameInternal)
				.withOptional("liquid", state(material.mLiquid, material.mLiquidUnit))
				.withOptional("gas", state(material.mGas, material.mGasUnit))
				.withOptional("plasma", state(material.mPlasma, material.mPlasmaUnit)));
		}
		return records;
	}

	/** So much of the fluid holds so much of the material. */
	private static Json.Fields state(FluidStack fluid, long materialAmount) {
		if (fluid == null) return null;
		return Json.fields().with("fluid", fluid.getFluid().getName()).with("amount", fluid.amount).with("materialAmount", materialAmount);
	}
}
