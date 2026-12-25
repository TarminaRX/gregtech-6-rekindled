package gregexport.tooltips;

import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.commons.RemappingClassAdapter;

import java.lang.reflect.Method;

/**
 * The original's client tooltip handler, {@code GT_API_Proxy_Client.onItemTooltip}, byte for byte in a class of its
 * own. The proxy itself cannot be loaded on a server, because its other methods use classes of the client.
 */
final class OriginalHandler {
	private static final String SOURCE = "gregapi/GT_API_Proxy_Client";
	private static final String COPY = "gregexport/tooltips/CopiedTooltipHandler";
	private static final String METHOD = "onItemTooltip";

	private final Object instance;
	private final Method method;

	private OriginalHandler(Object instance, Method method) {
		this.instance = instance;
		this.method = method;
	}

	static OriginalHandler load() throws Exception {
		LaunchClassLoader game = (LaunchClassLoader)OriginalHandler.class.getClassLoader();
		byte[] original = game.getClassBytes(SOURCE.replace('/', '.'));
		ClassWriter writer = new ClassWriter(0);
		ClassVisitor onlyHandler = new ClassVisitor(Opcodes.ASM5, writer) {
			@Override
			public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
				super.visit(version, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", new String[0]);
				MethodVisitor constructor = super.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
				constructor.visitCode();
				constructor.visitVarInsn(Opcodes.ALOAD, 0);
				constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
				constructor.visitInsn(Opcodes.RETURN);
				constructor.visitMaxs(1, 1);
				constructor.visitEnd();
			}

			@Override
			public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
				return null;
			}

			@Override
			public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
				return name.equals(METHOD) ? super.visitMethod(access, name, desc, signature, exceptions) : null;
			}

			@Override
			public void visitInnerClass(String name, String outerName, String innerName, int access) {}

			@Override
			public void visitSource(String source, String debug) {}
		};
		Remapper rename = new Remapper() {
			@Override
			public String map(String type) {
				return type.equals(SOURCE) ? COPY : type;
			}
		};
		new ClassReader(original).accept(new RemappingClassAdapter(onlyHandler, rename), ClassReader.EXPAND_FRAMES);
		byte[] copy = writer.toByteArray();
		Class<?> type = new ClassLoader(game) {
			Class<?> define() {
				return defineClass(COPY.replace('/', '.'), copy, 0, copy.length);
			}
		}.define();
		return new OriginalHandler(type.newInstance(), type.getMethod(METHOD, ItemTooltipEvent.class));
	}

	void run(ItemTooltipEvent event) {
		try {
			method.invoke(instance, event);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException(error);
		}
	}
}
