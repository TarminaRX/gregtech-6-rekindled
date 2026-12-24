import LZMA.LzmaInputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.commons.RemappingClassAdapter;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Makes a compile-only jar in which Minecraft and Forge use the SRG names the running game uses,
 * so the exporter can be compiled without a full ForgeGradle workspace.
 *
 * Usage: SrgJarBuilder output.jar forge-universal.jar minecraft-server.jar
 */
public class SrgJarBuilder {
	private static final String MAPPINGS = "deobfuscation_data-1.7.10.lzma";

	public static void main(String[] args) throws IOException {
		File output = new File(args[0]);
		File forge = new File(args[1]);
		Remapper mappings = readMappings(forge);
		Set<String> written = new HashSet<>();
		try (ZipOutputStream jar = new ZipOutputStream(new FileOutputStream(output))) {
			// Forge comes first: its classes win over vanilla ones, as they do at run time.
			for (int i = 1; i < args.length; i++) addRemappedClasses(new File(args[i]), mappings, jar, written);
		}
	}

	private static Remapper readMappings(File forge) throws IOException {
		final Map<String, String> classes = new HashMap<>(), fields = new HashMap<>(), methods = new HashMap<>();
		try (ZipFile zip = new ZipFile(forge);
			 BufferedReader lines = new BufferedReader(new InputStreamReader(
				 new LzmaInputStream(zip.getInputStream(zip.getEntry(MAPPINGS))), StandardCharsets.UTF_8))) {
			for (String line; (line = lines.readLine()) != null; ) {
				String[] parts = line.split(" ");
				if (parts[0].equals("CL:")) classes.put(parts[1], parts[2]);
				if (parts[0].equals("FD:")) fields.put(parts[1], simpleName(parts[2]));
				if (parts[0].equals("MD:")) methods.put(parts[1] + parts[2], simpleName(parts[3]));
			}
		}
		return new Remapper() {
			@Override public String map(String type) {
				return classes.containsKey(type) ? classes.get(type) : type;
			}
			@Override public String mapFieldName(String owner, String name, String descriptor) {
				String mapped = fields.get(owner + "/" + name);
				return mapped == null ? name : mapped;
			}
			@Override public String mapMethodName(String owner, String name, String descriptor) {
				String mapped = methods.get(owner + "/" + name + descriptor);
				return mapped == null ? name : mapped;
			}
		};
	}

	private static String simpleName(String path) {
		return path.substring(path.lastIndexOf('/') + 1);
	}

	private static void addRemappedClasses(File source, Remapper mappings, ZipOutputStream jar, Set<String> written) throws IOException {
		try (ZipFile zip = new ZipFile(source)) {
			for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements(); ) {
				ZipEntry entry = entries.nextElement();
				if (!entry.getName().endsWith(".class")) continue;
				String oldName = entry.getName().substring(0, entry.getName().length() - ".class".length());
				String newName = mappings.map(oldName);
				if (!written.add(newName)) continue;
				ClassWriter writer = new ClassWriter(0);
				new ClassReader(readFully(zip.getInputStream(entry))).accept(new RemappingClassAdapter(writer, mappings), ClassReader.SKIP_CODE);
				jar.putNextEntry(new ZipEntry(newName + ".class"));
				jar.write(writer.toByteArray());
				jar.closeEntry();
			}
		}
	}

	private static byte[] readFully(InputStream input) throws IOException {
		try (InputStream stream = input) {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			for (int count; (count = stream.read(buffer)) > 0; ) bytes.write(buffer, 0, count);
			return bytes.toByteArray();
		}
	}
}
