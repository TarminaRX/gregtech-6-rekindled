package gregexport.data;

import gregexport.PrivateFields;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import java.util.List;
import java.util.TreeSet;

/**
 * Writes NBT in the text form modern Minecraft parses. Keys are sorted, because the 1.7.10 text form
 * follows hash order, and strings are escaped, which 1.7.10 does not do.
 */
public final class NbtText {
	private NbtText() {}

	public static String write(NBTBase tag) {
		StringBuilder text = new StringBuilder();
		write(tag, text);
		return text.toString();
	}

	private static void write(NBTBase tag, StringBuilder text) {
		if (tag instanceof NBTTagCompound) {
			NBTTagCompound compound = (NBTTagCompound)tag;
			String separator = "{";
			for (Object key : new TreeSet<Object>(compound.func_150296_c())) {
				text.append(separator);
				String name = (String)key;
				if (name.matches("[A-Za-z0-9._+-]+")) text.append(name); else writeQuoted(name, text);
				text.append(':');
				NBTBase value = compound.func_74781_a(name);
				if (name.equals("gt.material") && value instanceof NBTTagString) MaterialReferences.noteName(((NBTTagString)value).func_150285_a_());
				write(value, text);
				separator = ",";
			}
			text.append(separator.equals("{") ? "{}" : "}");
		} else if (tag instanceof NBTTagList) {
			String separator = "[";
			for (Object element : (List<?>)PrivateFields.read(NBTTagList.class, tag, "field_74747_a")) {
				text.append(separator);
				write((NBTBase)element, text);
				separator = ",";
			}
			text.append(separator.equals("[") ? "[]" : "]");
		} else if (tag instanceof NBTTagString) {
			writeQuoted(((NBTTagString)tag).func_150285_a_(), text);
		} else if (tag instanceof NBTTagByteArray) {
			text.append("[B;");
			String separator = "";
			for (byte value : ((NBTTagByteArray)tag).func_150292_c()) { text.append(separator).append(value).append('b'); separator = ","; }
			text.append(']');
		} else if (tag instanceof NBTTagIntArray) {
			text.append("[I;");
			String separator = "";
			for (int value : ((NBTTagIntArray)tag).func_150302_c()) { text.append(separator).append(value); separator = ","; }
			text.append(']');
		} else {
			text.append(tag); // Numbers already print with their type suffix.
		}
	}

	private static void writeQuoted(String string, StringBuilder text) {
		text.append('"').append(string.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
	}
}
