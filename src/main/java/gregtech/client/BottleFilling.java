package gregtech.client;

import gregtech.fluid.FluidContainers;
import gregtech.machine.storage.shelf.OpenShelfBlockEntity;
import gregtech.registry.GTFluids;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** The bottles in a crate, with what is in them. */
final class BottleFilling implements FilledModel.Filling {
    private static final int BOTTLES_PER_ROW = 3;
    private static final int DISTANCE = 5;
    private static final int WIDTH = 4;
    private static final float GAP = 0.08F;
    private static final int FLUID_TOP = 12;
    private static final int NECK = 13;
    private static final int TOP = 16;
    private static final int NO_COLOR = 0xFFFFFF;
    private static final int RGB = 0xFFFFFF;
    private static final int FLUID_IN_BOTTLE = 250;

    /** @param fluid its picture, or null if the bottle is empty */
    private record Bottle(int slot, @Nullable ResourceLocation fluid, int color) {}

    private final Map<Bottle, List<BakedQuad>> faces = new ConcurrentHashMap<>();
    private final Function<ResourceLocation, TextureAtlasSprite> sprites;

    BottleFilling(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.sprites = sprites;
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        return contents == null ? null : bottles(contents.stream().toList());
    }

    @Override
    @SuppressWarnings("unchecked") // Only gets what the method above gives.
    public List<BakedQuad> facesOfItem(Object look) {
        return faces((List<Bottle>) look);
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        List<ItemStack> stacks = data.get(OpenShelfBlockEntity.SHOWN);
        return stacks == null ? List.of() : faces(bottles(stacks));
    }

    private List<BakedQuad> faces(List<Bottle> bottles) {
        return bottles.stream().flatMap(bottle -> faces.computeIfAbsent(bottle, this::bake).stream()).toList();
    }

    private static List<Bottle> bottles(List<ItemStack> stacks) {
        List<Bottle> bottles = new ArrayList<>();
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStack stack = stacks.get(slot);
            if (stack.isEmpty()) continue;
            FluidStack fluid = fluidIn(stack);
            if (fluid.isEmpty()) {
                bottles.add(new Bottle(slot, null, NO_COLOR));
            } else {
                IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
                bottles.add(new Bottle(slot, look.getStillTexture(fluid), look.getTintColor(fluid) & RGB));
            }
        }
        return bottles;
    }

    /** Experience looks like a potion of leaping, and whatever is unknown like water. */
    private static FluidStack fluidIn(ItemStack stack) {
        if (stack.is(Items.GLASS_BOTTLE)) return FluidStack.EMPTY;
        FluidStack known = FluidContainers.contentsOf(stack.copyWithCount(1));
        if (!known.isEmpty()) return known;
        Fluid fluid = stack.is(Items.EXPERIENCE_BOTTLE) ? GTFluids.get("potion.jump") : Fluids.WATER;
        return new FluidStack(fluid, FLUID_IN_BOTTLE);
    }

    private List<BakedQuad> bake(Bottle bottle) {
        int x = 1 + bottle.slot % BOTTLES_PER_ROW * DISTANCE;
        int z = 1 + bottle.slot / BOTTLES_PER_ROW * DISTANCE;
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            boolean isTop = side == Direction.UP;
            if (bottle.fluid != null) {
                add(quads, x + 2 * GAP, 1, z + 2 * GAP, WIDTH - 4 * GAP, FLUID_TOP, side, bottle.fluid, bottle.color);
            }
            add(quads, x + GAP, 1, z + GAP, WIDTH - 2 * GAP, NECK, side, part(isTop ? "top" : "sides"), NO_COLOR);
            add(quads, x + 1, NECK, z + 1, 2, TOP, side, part(isTop ? "cap" : "sides"), NO_COLOR);
        }
        return List.copyOf(quads);
    }

    private static ResourceLocation part(String name) {
        return ResourceLocation.fromNamespaceAndPath("gregtech", "block/bottle_crate/" + name);
    }

    private void add(List<BakedQuad> quads, float x, float bottom, float z, float width, float top, Direction side, ResourceLocation texture, int color) {
        quads.add(FilledModel.face(new Vector3f(x, bottom, z), new Vector3f(x + width, top, z + width), side, sprites.apply(texture), color,
                false, null, BlockModelRotation.X0_Y0));
    }
}
