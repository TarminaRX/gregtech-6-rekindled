package gregtech.bee;

import gregtech.registry.GTBees;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Makes other items count as something else as long as a test needs them, because this area only asks for tags. */
final class StandIn implements AutoCloseable {
    private final List<Runnable> undo = new ArrayList<>();

    /** A shovel, as if it came from another mod. */
    static StandIn scoop() {
        return new StandIn().tag(Items.IRON_SHOVEL, GTBees.SCOOPS);
    }

    static ItemStack scoopItem() {
        return new ItemStack(Items.IRON_SHOVEL);
    }

    @SuppressWarnings("deprecation")
    StandIn tag(Item item, TagKey<Item> tag) {
        Holder.Reference<Item> holder = item.builtInRegistryHolder();
        List<TagKey<Item>> before = holder.tags().toList();
        List<TagKey<Item>> after = new ArrayList<>(before);
        after.add(tag);
        bind(holder, after);
        undo.add(() -> bind(holder, before));
        return this;
    }

    private static void bind(Holder.Reference<Item> holder, Collection<TagKey<Item>> tags) {
        try {
            Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
            bind.setAccessible(true);
            bind.invoke(holder, tags);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot change tags", e);
        }
    }

    @Override
    public void close() {
        undo.forEach(Runnable::run);
    }
}
