package gregtech.integration.polymorph;

import com.illusivesoulworks.polymorph.api.common.base.IRecipePair;
import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.item.FluidDisplayItem;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Another mod adds two more ways to smelt copper dust. */
@ExtendWith(EphemeralTestServerProvider.class)
class MachineRecipeChoiceTest {
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack TWO_IRON = new ItemStack(Items.IRON_INGOT, 2);

    @Test
    void offersEveryRecipeAndStartsWithTheUsualOne(MinecraftServer server) {
        withClashingRecipes(server, site -> {
            BasicMachineBlockEntity oven = oven(site, site.center());
            MachineRecipeChoice choice = MachineRecipeChoice.of(oven);
            choice.tick();
            assertEquals(Set.of("1 gregtech:ingot/copper", "1 minecraft:iron_ingot", "2 minecraft:iron_ingot"),
                    choice.getRecipesList().stream().map(IRecipePair::getOutput).map(ItemStack::toString).collect(Collectors.toSet()));

            ItemStack usual = oven.recipes().find(site.level, oven.inputs()).orElseThrow().icon();
            assertTrue(ItemStack.matches(usual, choice.select(oven.inputs()).orElseThrow().icon()));
            assertTrue(ItemStack.matches(usual, highlighted(choice)));
        });
    }

    @Test
    void smeltsWhatThePlayerChose(MinecraftServer server) {
        withClashingRecipes(server, site -> {
            BasicMachineBlockEntity oven = oven(site, site.center());
            Player player = FakePlayerFactory.getMinecraft(site.level);
            player.setPos(site.center().getCenter());
            for (ItemStack wanted : List.of(TWO_IRON, IRON)) {
                oven.inventory().setStackInSlot(0, copperDust());
                oven.inventory().setStackInSlot(1, ItemStack.EMPTY);
                player.containerMenu = oven.createMenu(1, player.getInventory(), player);
                new ChooseRecipePayload(wanted).apply(player);
                assertTrue(ItemStack.matches(wanted, highlighted(MachineRecipeChoice.of(oven))));
                for (int i = 0; i < 16; i++) {
                    oven.energyReceiver(Direction.DOWN).insert(EnergyType.HEAT, 1, 16, false);
                    site.tick(1, oven);
                }
                assertTrue(ItemStack.matches(wanted, oven.inventory().getStackInSlot(1)));
            }
            player.containerMenu = player.inventoryMenu;
        });
    }

    @Test
    void ignoresWhatTheMachineCannotMake(MinecraftServer server) {
        withClashingRecipes(server, site -> {
            BasicMachineBlockEntity oven = oven(site, site.center());
            MachineRecipeChoice choice = MachineRecipeChoice.of(oven);
            choice.choose(IRON);
            choice.choose(new ItemStack(Items.DIAMOND));
            assertTrue(ItemStack.matches(IRON, choice.select(oven.inputs()).orElseThrow().icon()));

            // The choice only matters for inputs that allow it.
            oven.inventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
            assertEquals(Items.STONE, choice.select(oven.inputs()).orElseThrow().icon().getItem());
        });
    }

    @Test
    void staysChosenAfterReloadingTheWorld(MinecraftServer server) {
        withClashingRecipes(server, site -> {
            BasicMachineBlockEntity oven = oven(site, site.center());
            MachineRecipeChoice.of(oven).choose(TWO_IRON);
            CompoundTag saved = oven.saveWithoutMetadata(site.level.registryAccess());

            BasicMachineBlockEntity loaded = oven(site, site.center().above());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertTrue(ItemStack.matches(TWO_IRON, MachineRecipeChoice.of(loaded).select(loaded.inputs()).orElseThrow().icon()));
        });
    }

    /** Neither gives an item, so the pictures are those of the fluids. */
    @Test
    void mixersOfferConcreteAndFoam(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack concrete = FluidDisplayItem.of(new FluidStack(GTFluids.get("concrete"), 144));
            ItemStack foam = FluidDisplayItem.of(new FluidStack(GTFluids.get("ic2constructionfoam"), 1000));
            BasicMachineBlockEntity mixer = site.place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            mixer.fluidAccess(Direction.UP).fill(new FluidStack(GTFluids.get("water"), 1000), FluidAction.EXECUTE);
            mixer.inventory().setStackInSlot(0, dust("Concrete", 8));
            mixer.inventory().setStackInSlot(1, dust("Sand", 2));
            mixer.inventory().setStackInSlot(2, MaterialItemLookup.stack("dustSmall", MaterialCatalog.get().material("Clay"), 1));

            MachineRecipeChoice choice = MachineRecipeChoice.of(mixer);
            choice.tick();
            assertEquals(2, choice.getRecipesList().size());
            assertTrue(ItemStack.matches(foam, highlighted(choice)));
            for (ItemStack wanted : List.of(concrete, foam)) {
                assertTrue(choice.getRecipesList().stream().anyMatch(option -> ItemStack.matches(wanted, option.getOutput())));
                choice.choose(wanted);
                assertTrue(ItemStack.matches(wanted, highlighted(choice)));
                assertTrue(ItemStack.matches(wanted, choice.select(mixer.inputs()).orElseThrow().icon()));
            }

            // Whoever wants foam does not want the last five pieces to become concrete.
            mixer.inventory().setStackInSlot(0, dust("Concrete", 5));
            assertTrue(choice.select(mixer.inputs()).isEmpty());
            choice.choose(concrete);
            for (int i = 0; i < 100; i++) {
                mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ROTATION, 16, 1, false);
                site.tick(1, mixer);
            }
            assertTrue(mixer.fluidAccess(Direction.SOUTH).getFluidInTank(0).is(GTFluids.get("concrete")));
            assertEquals(3, mixer.inventory().getStackInSlot(0).getCount(), "The water is enough for two");
        });
    }

    private static ItemStack dust(String material, int count) {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), count);
    }

    private static ItemStack highlighted(MachineRecipeChoice choice) {
        return choice.getRecipesList().stream()
                .filter(option -> option.getResourceLocation().equals(choice.getSelectedRecipe().id()))
                .findFirst().orElseThrow().getOutput();
    }

    /** An oven full of copper dust that keeps its results. */
    private static BasicMachineBlockEntity oven(TestSite site, BlockPos pos) {
        site.level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        BasicMachineBlockEntity oven = site.place(pos, "oven/steel", BasicMachineBlockEntity.class);
        oven.inventory().setStackInSlot(0, copperDust());
        return oven;
    }

    private static ItemStack copperDust() {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Copper"), 1);
    }

    private static void withClashingRecipes(MinecraftServer server, Consumer<TestSite> test) {
        TestSite.on(server, site -> {
            Collection<RecipeHolder<?>> before = server.getRecipeManager().getRecipes();
            List<RecipeHolder<?>> recipes = new ArrayList<>(before);
            recipes.add(smelting("one_iron", copperDust().getItem(), IRON));
            recipes.add(smelting("two_iron", copperDust().getItem(), TWO_IRON));
            server.getRecipeManager().replaceRecipes(recipes);
            try {
                test.accept(site);
            } finally {
                server.getRecipeManager().replaceRecipes(before);
            }
        });
    }

    private static RecipeHolder<SmeltingRecipe> smelting(String name, Item input, ItemStack result) {
        return new RecipeHolder<>(GregTech.id("test/" + name),
                new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(input), result, 0, 200));
    }
}
