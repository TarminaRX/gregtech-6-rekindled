package gregexport.data;

import gregapi.oredict.OreDictMaterial;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Gives the name to write whenever an output file refers to a material, and remembers every material referred to.
 * That is how materials.json can include them all, and how missing ones are caught.
 */
public final class MaterialReferences {
	private MaterialReferences() {}

	private static final Set<OreDictMaterial> REFERRED = Collections.newSetFromMap(new IdentityHashMap<OreDictMaterial, Boolean>());

	public static String nameOf(OreDictMaterial material) {
		REFERRED.add(material);
		return material.mNameInternal;
	}

	/** For NBT, which holds bare names. The original falls back to its NULL material when a name is unknown. */
	static void noteName(String name) {
		OreDictMaterial material = OreDictMaterial.MATERIAL_MAP.get(name);
		if (material == null) throw new IllegalStateException("NBT refers to the unknown material \"" + name + "\".");
		REFERRED.add(material);
	}

	public static Set<OreDictMaterial> all() {
		return Collections.unmodifiableSet(REFERRED);
	}
}
