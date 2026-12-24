package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Follows the way from ores to electric components.
 *
 * <p>Uses the player of {@link SurvivalRouteTest}, who keeps everything to themselves, so this reaches in by reflection.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class ComponentRouteTest {
    private static final String COMPONENT = "component/";
    private static final String CIRCUITS = "circuits/";
    private static final List<String> WITHOUT_CIRCUITS = List.of("motor", "pump", "conveyor", "piston");
    private static final List<String> WITH_CIRCUITS = List.of("robot_arm", "field_generator", "emitter", "sensor");

    private final SurvivalRouteTest player = new SurvivalRouteTest();
    private final Set<Item> owned = owned();

    /**
     * What can be made, and what else could be if there were circuits of every kind.
     *
     * @param waiting nothing but circuits is missing, for these and for the components in them
     */
    private record Reach(Set<String> made, Set<String> waiting) {}

    /** Adds what the port cannot make yet, one step after the other. */
    @Test
    @Timeout(400) // It plays through everything before electricity.
    void whatIsMissingForEachVoltage(MinecraftServer server) {
        call("startWithOres");
        // An empty tag counts as a barrier, so whoever owns one could craft everything that waits for circuits.
        owned.remove(Items.BARRIER);
        craft(server, "craftAndCastEverything");
        set("canSpin", true);
        craft(server, "runAndCraftEverything");
        Reach nothing = reach(server);

        // An iron rod and four redstone, and what a coagulator makes of latex.
        add("stick", "IronMagnetic");
        addAll("Rubber");
        craft(server, "craftAndCastEverything");
        Reach byHand = reach(server);

        // From a bath of zinc and a polarizer.
        addAll("SteelGalvanized", "SteelMagnetic", "NeodymiumMagnetic");
        craft(server, "craftAndCastEverything");
        Reach withPolarizer = reach(server);

        // From an electrolyzer, and from a bath of titanium tetrachloride.
        addAll("Aluminium", "Titanium");
        craft(server, "craftAndCastEverything");
        Reach withLightMetals = reach(server);

        // From a nanoscale fabricator, which takes a sensor and a signal emitter itself.
        addAll("Graphene");
        craft(server, "craftAndCastEverything");
        Reach withGraphene = reach(server);

        // Sensors and force field emitters have no magnet and no cable.
        assertEquals(new Reach(Set.of(), all("field_generator/ulv", "field_generator/hv", "field_generator/ev", "field_generator/luv",
                "sensor/ulv", "sensor/hv")), nothing);
        assertEquals(new Reach(of(WITHOUT_CIRCUITS, "ulv"), all(of(WITH_CIRCUITS, "ulv"), "field_generator/hv", "field_generator/ev",
                "field_generator/luv", "sensor/hv", "emitter/hv")), byHand);
        // Stainless steel for HV is there long before aluminium for MV.
        assertEquals(new Reach(of(WITHOUT_CIRCUITS, "ulv", "lv", "hv"), all(of(WITH_CIRCUITS, "ulv", "lv", "hv"), "field_generator/ev",
                "field_generator/luv")), withPolarizer);
        assertEquals(new Reach(of(WITHOUT_CIRCUITS, "ulv", "lv", "mv", "hv", "ev", "iv"),
                all(of(WITH_CIRCUITS, "ulv", "lv", "mv", "hv", "ev", "iv"), "field_generator/luv")), withLightMetals);
        // Titanium and trinium also make trinitanium. No circuit is good enough for the last three.
        assertEquals(new Reach(of(WITHOUT_CIRCUITS, "ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "puv1"),
                of(WITH_CIRCUITS, "ulv", "lv", "mv", "hv", "ev", "iv", "luv")), withGraphene);
    }

    private static Set<String> of(List<String> kinds, String... voltages) {
        return kinds.stream().flatMap(kind -> Stream.of(voltages).map(voltage -> COMPONENT + kind + "/" + voltage))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> all(String... paths) {
        return all(Set.of(), paths);
    }

    private static Set<String> all(Set<String> some, String... paths) {
        Set<String> all = new TreeSet<>(some);
        Stream.of(paths).map(COMPONENT::concat).forEach(all::add);
        return all;
    }

    private Reach reach(MinecraftServer server) {
        Set<Item> before = Set.copyOf(owned);
        Set<String> waiting = new TreeSet<>();
        int found;
        do {
            found = waiting.size();
            for (RecipeHolder<?> recipe : recipes(server)) {
                Item component = recipe.value().getResultItem(server.registryAccess()).getItem();
                if (owned.contains(component) || !missing(recipe).stream().allMatch(name -> name.startsWith(CIRCUITS))) continue;
                owned.add(component);
                waiting.add(name(component));
            }
        } while (waiting.size() > found);
        owned.retainAll(before);
        return new Reach(before.stream().map(ComponentRouteTest::name).filter(name -> name.startsWith(COMPONENT))
                .collect(Collectors.toCollection(TreeSet::new)), waiting);
    }

    private static List<RecipeHolder<?>> recipes(MinecraftServer server) {
        return server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.id().getNamespace().equals(GregTech.MOD_ID) && recipe.id().getPath().startsWith(COMPONENT)).toList();
    }

    private Set<String> missing(RecipeHolder<?> recipe) {
        return recipe.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty())
                .filter(ingredient -> Arrays.stream(ingredient.getItems()).noneMatch(stack -> owned.contains(stack.getItem())))
                .map(ComponentRouteTest::name).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String name(Ingredient ingredient) {
        return Arrays.stream(ingredient.getValues()).map(value -> value instanceof Ingredient.TagValue tag ? tag.tag().location().getPath()
                : name(value.getItems().iterator().next().getItem())).collect(Collectors.joining(" or "));
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    /** Every form of these, also as wire. */
    private void addAll(String... materials) {
        for (String name : materials) {
            Material material = MaterialCatalog.get().material(name);
            MaterialCatalog.get().forms().forEach(form -> MaterialItemLookup.find(form, material).ifPresent(owned::add));
        }
    }

    private void add(String form, String material) {
        owned.add(MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1).getItem());
    }

    @SuppressWarnings("unchecked")
    private Set<Item> owned() {
        try {
            Field field = SurvivalRouteTest.class.getDeclaredField("owned");
            field.setAccessible(true);
            return (Set<Item>) field.get(player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void set(String name, boolean value) {
        try {
            Field field = SurvivalRouteTest.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void craft(MinecraftServer server, String name) {
        call(name, server);
    }

    private void call(String name, MinecraftServer... server) {
        try {
            Method method = SurvivalRouteTest.class.getDeclaredMethod(name, server.length == 0 ? new Class<?>[0] : new Class<?>[] {MinecraftServer.class});
            method.setAccessible(true);
            method.invoke(player, (Object[]) server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
