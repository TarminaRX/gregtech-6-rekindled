package gregexport;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;

/** Writes the output files with one record per line, compressing those whose name ends in ".gz", and remembers how many records each file got. */
public final class OutputFolder {
	private final File root;
	private final Map<String, Integer> recordCounts = new TreeMap<>();

	public OutputFolder(File root) {
		this.root = root;
	}

	/** A top-level array with one element per line. */
	public void writeArray(String path, Collection<?> records) throws IOException {
		try (Writer writer = open(path)) {
			writer.write("[\n");
			writeLines(writer, records);
			writer.write("]\n");
		}
		recordCounts.put(path, records.size());
	}

	/** A top-level object: its plain fields on one line, then one array field with one element per line. */
	public void writeObjectWithArray(String path, Json.Fields header, String arrayName, Collection<?> records) throws IOException {
		String start = Json.write(header);
		try (Writer writer = open(path)) {
			writer.write(start.substring(0, start.length() - 1) + ",\"" + arrayName + "\":[\n");
			writeLines(writer, records);
			writer.write("]}\n");
		}
		recordCounts.put(path, records.size());
	}

	/** A top-level object of arrays, with one element per line. */
	public void writeObjectOfArrays(String path, Map<String, ? extends Collection<?>> arrays) throws IOException {
		int records = 0;
		try (Writer writer = open(path)) {
			writer.write("{\n");
			for (Iterator<? extends Map.Entry<String, ? extends Collection<?>>> remaining = arrays.entrySet().iterator(); remaining.hasNext(); ) {
				Map.Entry<String, ? extends Collection<?>> array = remaining.next();
				writer.write(Json.write(array.getKey()) + ":[\n");
				writeLines(writer, array.getValue());
				writer.write(remaining.hasNext() ? "],\n" : "]\n");
				records += array.getValue().size();
			}
			writer.write("}\n");
		}
		recordCounts.put(path, records);
	}

	/** A top-level object of objects, with one innermost entry per line. */
	public void writeNestedObject(String path, Map<String, Map<String, String>> groups) throws IOException {
		int records = 0;
		try (Writer writer = open(path)) {
			writer.write("{\n");
			for (Iterator<Map.Entry<String, Map<String, String>>> remaining = groups.entrySet().iterator(); remaining.hasNext(); ) {
				Map.Entry<String, Map<String, String>> group = remaining.next();
				writer.write(Json.write(group.getKey()) + ":{\n");
				for (Iterator<Map.Entry<String, String>> entries = group.getValue().entrySet().iterator(); entries.hasNext(); ) {
					Map.Entry<String, String> entry = entries.next();
					writer.write(Json.write(entry.getKey()) + ":" + Json.write(entry.getValue()) + (entries.hasNext() ? ",\n" : "\n"));
					records++;
				}
				writer.write(remaining.hasNext() ? "},\n" : "}\n");
			}
			writer.write("}\n");
		}
		recordCounts.put(path, records);
	}

	public void writeText(String path, String text) throws IOException {
		try (Writer writer = open(path)) {
			writer.write(text);
		}
	}

	public Map<String, Integer> recordCounts() {
		return Collections.unmodifiableMap(recordCounts);
	}

	private Writer open(String path) throws IOException {
		File file = new File(root, path);
		file.getParentFile().mkdirs();
		OutputStream stream = new FileOutputStream(file);
		if (path.endsWith(".gz")) stream = new GZIPOutputStream(stream);
		return new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.UTF_8));
	}

	private static void writeLines(Writer writer, Collection<?> records) throws IOException {
		for (Iterator<?> remaining = records.iterator(); remaining.hasNext(); )
			writer.write(Json.write(remaining.next()) + (remaining.hasNext() ? ",\n" : "\n"));
	}
}
