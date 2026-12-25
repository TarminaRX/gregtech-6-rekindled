package gregtech.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import gregtech.GregTech;
import gregtech.block.misc.CoinBlockEntity;
import gregtech.block.misc.CoinData;
import gregtech.block.misc.CoinItem;
import gregtech.block.misc.CoinPicture;
import gregtech.material.MatterState;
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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;

/** Embossed coins, one in an inventory or up to sixteen piles of them in the world. Neighbouring points of the same height share a face. */
final class CoinFilling implements FilledModel.Filling {
    private static final int RGB = 0xFFFFFF;
    private static final int KNOWN = 512;
    private static final float PILE_WIDTH = 4;
    /** The lower and upper end of a coin in the inventory. */
    private static final float ITEM_BOTTOM = 7;
    private static final float ITEM_TOP = 9;

    private final TextureAtlasSprite embossed;
    private final TextureAtlasSprite top;
    private final TextureAtlasSprite bottom;
    private final TextureAtlasSprite sides;
    private final Cache<Object, List<BakedQuad>> known = CacheBuilder.newBuilder().maximumSize(KNOWN).build();

    CoinFilling(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        embossed = sprites.apply(GregTech.id("block/coin/embossed"));
        top = sprites.apply(GregTech.id("block/coin/top"));
        bottom = sprites.apply(GregTech.id("block/coin/bottom"));
        sides = sprites.apply(GregTech.id("block/coin/side"));
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        return CoinItem.dataOf(stack);
    }

    @Override
    public List<BakedQuad> facesOfItem(Object look) {
        return remember(look, () -> {
            List<BakedQuad> faces = new ArrayList<>();
            CoinData coin = (CoinData) look;
            addCoin(faces, coin, 0, 0, 1, ITEM_BOTTOM, ITEM_TOP, false);
            return faces;
        });
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        CoinBlockEntity.Look look = data.get(CoinBlockEntity.SHOWN);
        return look == null ? List.of() : remember(look, () -> {
            List<BakedQuad> faces = new ArrayList<>();
            for (int pile = 0; pile < CoinBlockEntity.PILES; pile++) {
                int height = look.piles().get(pile);
                if (height == 0) continue;
                float x = pile / 4 * PILE_WIDTH;
                float z = pile % 4 * PILE_WIDTH;
                if (look.coin().picture().isFlat()) addSmoothPile(faces, colorOf(look.coin()), x, z, height);
                else addCoin(faces, look.coin(), x, z, PILE_WIDTH / CoinPicture.SIZE, 0, height, true);
            }
            return faces;
        });
    }

    private List<BakedQuad> remember(Object look, Callable<List<BakedQuad>> bake) {
        try {
            return known.get(look, bake);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Cannot show " + look, e);
        }
    }

    private static int colorOf(CoinData coin) {
        return coin.materialUsed().colors().opaqueArgb(MatterState.SOLID) & RGB;
    }

    private void addSmoothPile(List<BakedQuad> faces, int color, float x, float z, float height) {
        Vector3f from = new Vector3f(x, 0, z);
        Vector3f to = new Vector3f(x + PILE_WIDTH, height, z + PILE_WIDTH);
        for (Direction side : Direction.values()) add(faces, from, to, side, side == Direction.UP ? top : side == Direction.DOWN ? bottom : sides, color);
    }

    /**
     * @param scale         the width of a point
     * @param isEmbossedBelow whether the lower side has the picture as well
     */
    private void addCoin(List<BakedQuad> faces, CoinData coin, float left, float back, float scale, float low, float high, boolean isEmbossedBelow) {
        int color = colorOf(coin);
        for (int x = 0; x < CoinPicture.SIZE; x++) {
            for (int start = 0; start < CoinPicture.SIZE; ) {
                int thickness = coin.picture().thickness(x, start);
                int end = start + 1;
                while (end < CoinPicture.SIZE && coin.picture().thickness(x, end) == thickness) end++;
                if (thickness > 0) addRow(faces, coin, color, x, start, end, thickness, left, back, scale, low, high, isEmbossedBelow);
                start = end;
            }
        }
    }

    /** Points of the same thickness that lie side by side. A step down is a quarter of a sixteenth. */
    private void addRow(List<BakedQuad> faces, CoinData coin, int color, int x, int start, int end, int thickness,
                        float left, float back, float scale, float low, float high, boolean isEmbossedBelow) {
        float depth = (CoinPicture.THICKNESS - thickness) / 4F;
        float bottom = isEmbossedBelow ? low + depth : low;
        Vector3f from = new Vector3f(left + x * scale, bottom, back + start * scale);
        Vector3f to = new Vector3f(left + (x + 1) * scale, high - depth, back + end * scale);
        add(faces, from, to, Direction.UP, embossed, color);
        add(faces, from, to, Direction.DOWN, embossed, color);
        if (start == 0 || coin.picture().thickness(x, start - 1) < thickness) add(faces, from, to, Direction.NORTH, sides, color);
        if (end == CoinPicture.SIZE || coin.picture().thickness(x, end) < thickness) add(faces, from, to, Direction.SOUTH, sides, color);
        for (int z = start; z < end; z++) {
            Vector3f pointFrom = new Vector3f(from.x, from.y, back + z * scale);
            Vector3f pointTo = new Vector3f(to.x, to.y, back + (z + 1) * scale);
            if (x == 0 || coin.picture().thickness(x - 1, z) < thickness) add(faces, pointFrom, pointTo, Direction.WEST, sides, color);
            if (x == CoinPicture.SIZE - 1 || coin.picture().thickness(x + 1, z) < thickness) add(faces, pointFrom, pointTo, Direction.EAST, sides, color);
        }
    }

    private static void add(List<BakedQuad> faces, Vector3f from, Vector3f to, Direction side, TextureAtlasSprite sprite, int color) {
        faces.add(FilledModel.face(from, to, side, sprite, color, false, null, BlockModelRotation.X0_Y0));
    }
}
