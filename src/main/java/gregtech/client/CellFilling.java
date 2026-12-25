package gregtech.client;

import gregtech.machine.tank.cell.CellBlockEntity;
import gregtech.machine.tank.cell.CellItem;
import gregtech.registry.GTCells;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;

/** The fluid behind the four windows of a capsule cell, and the colour of its material. */
final class CellFilling implements FilledModel.Filling {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;
    private static final int RGB = 0xFFFFFF;
    /** The windows are part of the picture of the sides. This is where they are, in sixteenths of a block. */
    private static final int LEFT = 7;
    private static final int RIGHT = 9;
    private static final int BOTTOM = 2;
    private static final int TOP = 10;
    /** In front of the body, so that the two do not flicker. */
    private static final float NEAR = 4.99F;
    private static final float FAR = 11.01F;

    private record Look(ResourceLocation texture, int color) {}

    private final Map<Look, List<BakedQuad>> faces = new ConcurrentHashMap<>();
    private final Function<ResourceLocation, TextureAtlasSprite> sprites;

    private CellFilling(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.sprites = sprites;
    }

    static void fillModels(ModelEvent.ModifyBakingResult event) {
        CellFilling filling = new CellFilling(texture -> event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, texture)));
        Map<BakedModel, BakedModel> filled = new HashMap<>();
        GTCells.byId().values().forEach(cell -> Stream.of(BlockModelShaper.stateToModelLocation(cell.get().defaultBlockState()), ModelResourceLocation.inventory(cell.getId()))
                .forEach(location -> event.getModels().computeIfPresent(location, (id, empty) -> filled.computeIfAbsent(empty, model -> new FilledModel(model, filling)))));
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTCells.byId().values().forEach(cell -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? OPAQUE | cell.get().color() : NO_TINT, cell.get()));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTCells.byId().values().forEach(cell -> event.register((stack, layer) -> layer == TINTED_LAYER ? OPAQUE | cell.get().color() : NO_TINT, cell));
    }

    private static @Nullable Look lookOf(@Nullable FluidStack fluid) {
        if (fluid == null || fluid.isEmpty()) return null;
        IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
        return new Look(look.getStillTexture(fluid), look.getTintColor(fluid) & RGB);
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        return lookOf(CellItem.fluidIn(stack));
    }

    @Override
    public List<BakedQuad> facesOfItem(Object look) {
        return faces.computeIfAbsent((Look) look, this::bake);
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        Look look = lookOf(data.get(CellBlockEntity.SHOWN));
        return look == null ? List.of() : facesOfItem(look);
    }

    private List<BakedQuad> bake(Look look) {
        TextureAtlasSprite sprite = sprites.apply(look.texture);
        return List.of(window(new Vector3f(LEFT, BOTTOM, NEAR), new Vector3f(RIGHT, TOP, FAR), Direction.NORTH, sprite, look.color),
                window(new Vector3f(LEFT, BOTTOM, NEAR), new Vector3f(RIGHT, TOP, FAR), Direction.SOUTH, sprite, look.color),
                window(new Vector3f(NEAR, BOTTOM, LEFT), new Vector3f(FAR, TOP, RIGHT), Direction.WEST, sprite, look.color),
                window(new Vector3f(NEAR, BOTTOM, LEFT), new Vector3f(FAR, TOP, RIGHT), Direction.EAST, sprite, look.color));
    }

    private static BakedQuad window(Vector3f from, Vector3f to, Direction side, TextureAtlasSprite sprite, int color) {
        return FilledModel.face(from, to, side, sprite, color, false, null, BlockModelRotation.X0_Y0);
    }
}
