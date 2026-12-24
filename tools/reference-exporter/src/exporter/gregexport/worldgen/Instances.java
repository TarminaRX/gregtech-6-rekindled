package gregexport.worldgen;

import sun.misc.Unsafe;

import java.lang.reflect.Field;

/** Makes objects of game classes whose constructors need a running game. */
final class Instances {
	private Instances() {}

	static <T> T withoutConstructor(Class<T> type) {
		try {
			Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
			unsafe.setAccessible(true);
			return type.cast(((Unsafe)unsafe.get(null)).allocateInstance(type));
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot create " + type, error);
		}
	}

	/** Also changes final fields. */
	static void setField(Class<?> owner, Object instance, String name, Object value) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			field.set(instance, value);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot change " + owner.getName() + "." + name, error);
		}
	}
}
