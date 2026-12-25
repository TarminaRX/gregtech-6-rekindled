package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.mass.MassStorageContents;
import gregtech.machine.storage.mass.MassStorageItem;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The tape around a mass storage in the inventory and the number on it. In the world {@link MassStorageRenderer} writes it. */
final class StorageFilling implements FilledModel.Filling {
    private static final int BLOCK = 16;
    private static final int NO_COLOR = 0xFFFFFF;

    private record Look(MassStorageBlock.Kind kind, boolean isTaped, List<StorageDigits.Digit> digits) {}

    private final Function<ResourceLocation, TextureAtlasSprite> sprites;

    StorageFilling(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.sprites = sprites;
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        MassStorageContents contents = MassStorageItem.contentsOf(stack);
        if (!contents.hasKind() || !(stack.getItem() instanceof MassStorageItem item)) return null;
        MassStorageBlock block = (MassStorageBlock) item.getBlock();
        return new Look(block.kind(), contents.has(MassStorageContents.TAPED), StorageDigits.of(block, contents.amount()));
    }

    @Override
    public List<BakedQuad> facesOfItem(Object item) {
        Look look = (Look) item;
        List<BakedQuad> quads = new ArrayList<>();
        if (look.isTaped) {
            TextureAtlasSprite tape = sprites.apply(GregTech.id("block/mass_storage/duct_tape"));
            for (Direction side : Direction.values()) {
                quads.add(FilledModel.face(new Vector3f(), new Vector3f(BLOCK), side, tape, NO_COLOR, false, null, BlockModelRotation.X0_Y0));
            }
        }
        for (StorageDigits.Digit digit : look.digits) {
            // Seen from the north, the left is in the east.
            float right = BLOCK - digit.x() - StorageDigits.SIZE;
            quads.add(FilledModel.face(new Vector3f(right, StorageDigits.BOTTOM, -StorageDigits.GAP * BLOCK),
                    new Vector3f(right + StorageDigits.SIZE, StorageDigits.BOTTOM + StorageDigits.SIZE, 0), Direction.NORTH,
                    sprites.apply(digit.texture()), digit.color(), true, new float[] {0, 0, BLOCK / 2F, BLOCK / 2F}, BlockModelRotation.X0_Y0));
        }
        return quads;
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        return List.of();
    }
}
