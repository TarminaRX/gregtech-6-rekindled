package gregtech.block.misc;

import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Sixteen small piles of the same coin. */
public final class CoinBlockEntity extends ShownBlockEntity {
    /** @param piles how many coins each of them has */
    public record Look(CoinData coin, List<Integer> piles) {}

    public static final ModelProperty<Look> SHOWN = new ModelProperty<>();
    public static final int PILES = 16;
    public static final int HIGHEST_PILE = 16;
    private static final int PILES_PER_ROW = 4;

    private @Nullable CoinData coin;
    private final int[] piles = new int[PILES];

    public CoinBlockEntity(BlockPos pos, BlockState state) {
        super(GTMiscBlocks.COIN_ENTITY.get(), pos, state);
    }

    /** @param x from 0 to 1, as is z */
    static int pileAt(double x, double z) {
        return Math.clamp((int) (x * PILES_PER_ROW), 0, PILES_PER_ROW - 1) * PILES_PER_ROW + Math.clamp((int) (z * PILES_PER_ROW), 0, PILES_PER_ROW - 1);
    }

    int pile(int number) {
        return piles[number];
    }

    int total() {
        return IntStream.of(piles).sum();
    }

    /** @param count may be negative */
    void add(int pile, int count) {
        piles[pile] += count;
        show();
    }

    void setCoin(@Nullable CoinData coin) {
        this.coin = coin;
        show();
    }

    boolean isOf(@Nullable CoinData other) {
        return coin != null && coin.equals(other);
    }

    ItemStack stack(int count) {
        return coin == null ? ItemStack.EMPTY : GTMiscBlocks.coins(coin, count);
    }

    /** Takes as many as there is room for, and scatters them over all piles. */
    int pour(int count, RandomSource random) {
        int poured = Math.min(count, PILES * HIGHEST_PILE - total());
        int all = total() + poured;
        Arrays.fill(piles, 0);
        while (all > 0) {
            int pile = random.nextInt(PILES);
            if (piles[pile] >= HIGHEST_PILE) continue;
            piles[pile]++;
            all--;
        }
        show();
        return poured;
    }

    @Override
    public ModelData getModelData() {
        return coin == null ? ModelData.EMPTY : ModelData.of(SHOWN, new Look(coin, IntStream.of(piles).boxed().toList()));
    }

    /** In whole stacks. */
    List<ItemStack> drops() {
        List<ItemStack> drops = new ArrayList<>();
        for (int left = total(); left > 0 && coin != null; left -= GTMiscBlocks.COIN_ITEM.get().getDefaultMaxStackSize()) {
            drops.add(stack(Math.min(left, GTMiscBlocks.COIN_ITEM.get().getDefaultMaxStackSize())));
        }
        return drops;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (coin != null) CoinData.CODEC.encodeStart(NbtOps.INSTANCE, coin).ifSuccess(saved -> tag.put("coin", saved));
        tag.putIntArray("piles", piles);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        coin = tag.contains("coin") ? CoinData.CODEC.parse(NbtOps.INSTANCE, tag.get("coin")).result().orElse(null) : null;
        int[] saved = tag.getIntArray("piles");
        for (int pile = 0; pile < PILES; pile++) piles[pile] = pile < saved.length ? Math.clamp(saved[pile], 0, HIGHEST_PILE) : 0;
    }
}
