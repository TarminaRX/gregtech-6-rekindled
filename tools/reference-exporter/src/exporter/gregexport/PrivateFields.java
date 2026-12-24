package gregexport;

import java.lang.reflect.Field;

/** Reads fields the original mod does not make public. */
public final class PrivateFields {
	private PrivateFields() {}

	public static Object read(Class<?> owner, Object instance, String name) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(instance);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot read " + owner.getName() + "." + name, error);
		}
	}
}
