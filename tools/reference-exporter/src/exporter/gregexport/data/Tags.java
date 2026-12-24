package gregexport.data;

import gregapi.code.ITagDataContainer;
import gregapi.code.TagData;

import java.util.Set;
import java.util.TreeSet;

final class Tags {
	private Tags() {}

	static Set<String> namesOf(ITagDataContainer<?> container) {
		Set<String> names = new TreeSet<>();
		for (TagData tag : TagData.TAGS) if (container.contains(tag)) names.add(tag.mName);
		return names;
	}
}
