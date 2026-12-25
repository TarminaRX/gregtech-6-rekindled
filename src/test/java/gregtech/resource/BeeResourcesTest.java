package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import gregtech.GregTech;
import gregtech.bee.BeeKind;
import gregtech.bee.BeeStacks;
import gregtech.bee.BeeStage;
import gregtech.bee.BumblebeeItem;
import gregtech.bee.Comb;
import gregtech.bee.Genes;
import gregtech.bee.GenesCodec;
import gregtech.bee.Stings;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBees;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Numbers, names, pictures, texts, drops and recipes of everything about bees. */
@ExtendWith(EphemeralTestServerProvider.class)
class BeeResourcesTest {
    private static final Map<ResourceLocation, String> ASSETS = GeneratedPacks.createFiles(PackType.CLIENT_RESOURCES);
    private static final JsonObject NAMES = JsonParser.parseString(ASSETS.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();

    private static String englishName(Item item) {
        return NAMES.get(item.getDescriptionId()).getAsString();
    }

    @Test
    void everyOldNumberIsAnItemWithItsOldName(MinecraftServer server) {
        assertEquals(640, GTBees.bees().count());
        assertEquals(640, OldItems.find(GTBees.ORIGINAL_BEES, OldItems.ANY_META).size());
        for (int number : new int[] {0, 1, 2, 4, 5, 6, 7, 9}) {
            Item bee = OldItems.find(GTBees.ORIGINAL_BEES, 10_320 + number).iterator().next();
            assertEquals(BeeKind.of(10_320), ((BumblebeeItem) bee).kind());
            assertEquals(number, ((BumblebeeItem) bee).stage().number());
        }
        assertEquals("Wild Bumblebee Drone", englishName(GTBees.bee(BeeKind.of(0), BeeStage.DRONE)));
        assertEquals("Dumblebee (Dead & Scanned)", englishName(GTBees.bee(BeeKind.of(230), BeeStage.SCANNED_DEAD)));
        assertEquals("Bumble Hive", englishName(GTBees.HIVE.asItem()));
        assertEquals("Advanced Bumbliary", englishName(GTBees.ADVANCED_BUMBLIARY.asItem()));
        for (Comb comb : Comb.values()) {
            assertEquals(Set.of(GTBees.comb(comb)), OldItems.find(GTBees.ORIGINAL_COMBS, comb.number()));
            assertEquals(comb.englishName(), englishName(GTBees.comb(comb)));
        }
        for (int block : new int[] {32007, 32741, 32755}) assertEquals(1, OldItems.find(OldItems.MACHINES, block).size());
    }

    /** The game cuts a moving picture into frames by what lies next to it. The original has wrong sizes there, which its game did not read. */
    @Test
    void movingPicturesHaveSquareFrames(MinecraftServer server) throws IOException {
        Set<String> pictures = new TreeSet<>();
        for (BeeKind kind : BeeKind.all()) pictures.add("item/bumblebee/" + kind.path());
        for (Comb comb : Comb.values()) pictures.add("item/comb/" + comb.path());
        for (String picture : pictures) {
            String path = "/assets/gregtech/textures/" + picture + ".png";
            BufferedImage image;
            try (InputStream stream = getClass().getResourceAsStream(path)) {
                image = ImageIO.read(stream);
            }
            try (InputStream stream = getClass().getResourceAsStream(path + ".mcmeta")) {
                assertEquals(image.getHeight() != image.getWidth(), stream != null, picture);
                if (stream == null) continue;
                JsonObject animation = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("animation");
                assertFalse(animation.has("width") || animation.has("height"), picture);
                assertEquals(0, image.getHeight() % image.getWidth());
            }
        }
        for (String screen : List.of("bumbliary", "advanced_bumbliary")) {
            assertTrue(getClass().getResource("/assets/gregtech/textures/gui/machine/" + screen + ".png") != null);
        }
    }

    private static List<Component> tooltip(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        return lines;
    }

    private static void checkTexts(Component text, Set<String> missing) {
        if (text.getContents() instanceof TranslatableContents translated) {
            if (!NAMES.has(translated.getKey())
                    && !"tooltip.gregtech.crucible.thermometer".equals(translated.getKey())) missing.add(translated.getKey());
            for (Object value : translated.getArgs()) if (value instanceof Component part) checkTexts(part, missing);
        }
        text.getSiblings().forEach(part -> checkTexts(part, missing));
    }

    @Test
    void everyTextHasWords(MinecraftServer server) {
        Set<String> missing = new TreeSet<>();
        Genes.Home home = new Genes.Home(300, 0.5F, true, true, false);
        GTBees.bees().forEach(bee -> {
            ItemStack stack = new ItemStack(bee.get());
            int withoutGenes = bee.get().kind().description().isEmpty() ? 3 : 4;
            assertEquals(withoutGenes, tooltip(stack).size());
            tooltip(stack).forEach(line -> checkTexts(line, missing));
            stack.set(GTBees.GENES, Genes.wild(home, new Random(bee.get().kind().number())));
            assertEquals(withoutGenes - 1 + (bee.get().stage().isScanned() ? 6 : 1), tooltip(stack).size());
            tooltip(stack).forEach(line -> checkTexts(line, missing));
            checkTexts(stack.getHoverName(), missing);
        });
        GTBees.bumbliaries().forEach(block -> tooltip(new ItemStack(block)).forEach(line -> checkTexts(line, missing)));
        assertEquals(Set.of(), missing);
    }

    @Test
    void genesSurviveSavingAndTravelling(MinecraftServer server) {
        for (int seed = 0; seed < 50; seed++) {
            Genes genes = Genes.wild(new Genes.Home(200 + seed, seed / 50F, seed % 2 == 0, seed % 3 == 0, seed % 5 == 0), new Random(seed));
            JsonElement saved = GenesCodec.SAVED.encodeStart(JsonOps.INSTANCE, genes).getOrThrow();
            assertEquals(genes, GenesCodec.SAVED.parse(JsonOps.INSTANCE, saved).getOrThrow());
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
            GenesCodec.SENT.encode(buffer, genes);
            assertEquals(genes, GenesCodec.SENT.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        }
    }

    @Test
    void stagesKeepEverythingElse(MinecraftServer server) {
        ItemStack bee = BeeStacks.create(BeeKind.of(0), BeeStage.DRONE, 5, Genes.ofAnybody(new Random(0)));
        ItemStack dead = BeeStacks.with(bee, BeeStage.DEAD);
        assertEquals(5, dead.getCount());
        assertEquals(bee.get(GTBees.GENES), dead.get(GTBees.GENES));
        assertTrue(dead.is(GTBees.bee(BeeKind.of(0), BeeStage.DEAD)));
    }

    @Test
    void stingsGoThroughArmour(MinecraftServer server) {
        var types = server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for (var sting : List.of(Stings.STING, Stings.FIERY_STING)) {
            assertTrue(types.getHolderOrThrow(sting).is(DamageTypeTags.BYPASSES_ARMOR));
            assertEquals(sting == Stings.FIERY_STING, types.getHolderOrThrow(sting).is(DamageTypeTags.IS_FIRE));
            assertTrue(NAMES.has("death.attack." + types.getOrThrow(sting).msgId()));
        }
    }

    @Test
    void bumbliariesAreMadeLikeInTheOriginal(MinecraftServer server) {
        List<JsonObject> recipes = ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output")
                && recipe.getAsJsonObject("output").get("item").getAsString().equals(OldItems.MACHINES)
                && Set.of(32007, 32741, 32755).contains(recipe.getAsJsonObject("output").get("meta").getAsInt()));
        assertEquals(2, recipes.size(), "Nobody can make a hive");
        ItemStack plate = new ItemStack(OldItems.find("gregtech:gt.block.planks", 10).iterator().next());
        ItemStack screw = MaterialItemLookup.stack("screw", MaterialCatalog.get().material("Iron"), 1);
        ItemStack screwdriver = GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood"));
        ItemStack made = Crafting.craft(server, 3, 3, plate, plate, plate, plate, new ItemStack(GTBees.HIVE), plate, screw, screwdriver, screw);
        assertTrue(ItemStack.matches(new ItemStack(GTBees.BUMBLIARY), made), made.toString());

        boolean hasHoney = !OldItems.find(OldItems.SMALL_THINGS, 2008).isEmpty();
        ItemStack steel = MaterialItemLookup.stack("plate", MaterialCatalog.get().material("StainlessSteel"), 1);
        ItemStack honey = hasHoney ? new ItemStack(OldItems.find(OldItems.SMALL_THINGS, 2008).iterator().next()) : ItemStack.EMPTY;
        ItemStack advanced = Crafting.craft(server, 3, 3, steel, new ItemStack(GTBees.comb(Comb.CLAY)), steel, honey, new ItemStack(GTBees.BUMBLIARY), honey,
                steel, new ItemStack(Items.CHEST), steel);
        assertEquals(hasHoney, advanced.is(GTBees.ADVANCED_BUMBLIARY.asItem()), "It waits for buckets of honey");
    }

    @Test
    void combsAreGrouped(MinecraftServer server) {
        for (Comb comb : Comb.values()) {
            assertTrue(new ItemStack(GTBees.comb(comb)).is(GTBees.COMBS));
            assertEquals(comb.isCrossbred(), new ItemStack(GTBees.comb(comb)).is(GTBees.CROSSBRED_COMBS));
        }
    }
}
