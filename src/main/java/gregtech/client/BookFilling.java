package gregtech.client;

import gregtech.machine.storage.shelf.BookLook;
import gregtech.machine.storage.shelf.BookshelfBlock;
import gregtech.machine.storage.shelf.BookshelfBlockEntity;
import gregtech.machine.storage.shelf.OpenShelfBlockEntity;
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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** The books in a bookshelf. As an item it has none. */
final class BookFilling implements FilledModel.Filling {
    private static final int SLOTS_PER_SIDE = BookshelfBlockEntity.SLOTS / 2;
    /** In sixteenths of a block, counted from the front. */
    private static final int WIDTH = 2;
    private static final int HEIGHT = 6;
    private static final int UPPER_ROW = 9;
    private static final int LOWER_ROW = 1;
    private static final int FRONT = 2;
    private static final int DEPTH = 5;

    private record Book(Direction facing, int slot, BookLook look) {}

    private final Map<Book, List<BakedQuad>> faces = new ConcurrentHashMap<>();
    private final Function<ResourceLocation, TextureAtlasSprite> sprites;

    BookFilling(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.sprites = sprites;
    }

    @Override
    public @Nullable Object of(ItemStack stack) {
        return null;
    }

    @Override
    public List<BakedQuad> facesOfItem(Object look) {
        return List.of();
    }

    @Override
    public List<BakedQuad> facesOfBlock(BlockState state, ModelData data) {
        List<ItemStack> stacks = data.get(OpenShelfBlockEntity.SHOWN);
        if (stacks == null) return List.of();
        List<BakedQuad> all = new ArrayList<>();
        for (int slot = 0; slot < stacks.size(); slot++) {
            BookLook look = BookLook.of(stacks.get(slot));
            if (look != BookLook.NONE) all.addAll(faces.computeIfAbsent(new Book(state.getValue(BookshelfBlock.FACING), slot, look), this::bake));
        }
        return all;
    }

    /** Books at the back are the same, turned around. */
    private List<BakedQuad> bake(Book book) {
        BlockModelRotation rotation = FilledModel.turnedTo(book.slot < SLOTS_PER_SIDE ? book.facing : book.facing.getOpposite());
        int place = book.slot % SLOTS_PER_SIDE;
        int x = 1 + place % BookshelfBlockEntity.BOOKS_PER_ROW * WIDTH;
        int y = place < BookshelfBlockEntity.BOOKS_PER_ROW ? UPPER_ROW : LOWER_ROW;
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction side : List.of(Direction.NORTH, Direction.EAST, Direction.WEST)) {
            TextureAtlasSprite sprite = sprites.apply(ResourceLocation.parse(book.look.texture(side == Direction.NORTH)));
            quads.add(FilledModel.face(new Vector3f(x, y, FRONT), new Vector3f(x + WIDTH, y + HEIGHT, FRONT + DEPTH), side, sprite,
                    book.look.color(), false, null, rotation));
        }
        return List.copyOf(quads);
    }
}
