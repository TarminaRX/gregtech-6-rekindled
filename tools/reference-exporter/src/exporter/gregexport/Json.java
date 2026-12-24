package gregexport;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Turns maps, collections, numbers, booleans and strings into compact JSON. */
public final class Json {
	private Json() {}

	/** A JSON object that keeps its fields in the order they were added and can skip absent ones. */
	public static final class Fields extends LinkedHashMap<String, Object> {
		public Fields with(String name, Object value) {
			put(name, value);
			return this;
		}

		public Fields withOptional(String name, Object value) {
			if (value != null) put(name, value);
			return this;
		}
	}

	/** Text that is already JSON. */
	public static final class Raw {
		private final String text;

		public Raw(String text) {
			this.text = text;
		}
	}

	public static Fields fields() {
		return new Fields();
	}

	public static String write(Object value) {
		StringBuilder text = new StringBuilder();
		write(value, text);
		return text.toString();
	}

	private static void write(Object value, StringBuilder text) {
		if (value == null || value instanceof Boolean) {
			text.append(value);
		} else if (value instanceof Raw) {
			text.append(((Raw)value).text);
		} else if (value instanceof Number) {
			double number = ((Number)value).doubleValue();
			if (Double.isNaN(number) || Double.isInfinite(number)) throw new IllegalArgumentException("JSON cannot hold " + value);
			text.append(value);
		} else if (value instanceof Map) {
			char separator = '{';
			for (Map.Entry<?, ?> entry : ((Map<?, ?>)value).entrySet()) {
				text.append(separator);
				writeString(entry.getKey().toString(), text);
				text.append(':');
				write(entry.getValue(), text);
				separator = ',';
			}
			text.append(separator == '{' ? "{}" : "}");
		} else if (value instanceof Collection) {
			char separator = '[';
			for (Object element : (Collection<?>)value) {
				text.append(separator);
				write(element, text);
				separator = ',';
			}
			text.append(separator == '[' ? "[]" : "]");
		} else {
			writeString(value.toString(), text);
		}
	}

	private static void writeString(String string, StringBuilder text) {
		text.append('"');
		for (int i = 0; i < string.length(); i++) {
			char character = string.charAt(i);
			if (character == '"' || character == '\\') text.append('\\').append(character);
			else if (character == '\n') text.append("\\n");
			else if (character < ' ') text.append(String.format("\\u%04x", (int)character));
			else text.append(character);
		}
		text.append('"');
	}
}
