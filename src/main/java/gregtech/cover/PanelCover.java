package gregtech.cover;

import gregtech.registry.GTSounds;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;
import java.util.function.Consumer;

/** A plain plate, which only covers what is behind it. A chisel goes through its designs. */
public class PanelCover extends Cover {
    private static final long CHISEL_EFFORT = 100;

    private final List<List<CoverPicture>> designs;
    private final boolean hasBase;
    private final boolean isStone;

    /**
     * @param designs the layers of each design
     * @param hasBase whether only the front looks like that, while the rest is of plain metal
     * @param isStone whether it sounds like stone
     */
    public PanelCover(List<List<CoverPicture>> designs, boolean hasBase, boolean isStone) {
        this.designs = designs;
        this.hasBase = hasBase;
        this.isStone = isStone;
    }

    @Override
    public boolean isDecorative() {
        return true;
    }

    @Override
    protected SoundEvent placingSound() {
        return isStone ? SoundEvents.STONE_BREAK : GTSounds.SCREWDRIVER.get();
    }

    @Override
    protected SoundEvent removingSound() {
        return isStone ? SoundEvents.STONE_BREAK : SoundEvents.ITEM_BREAK;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.CHISEL || designs.size() == 1) return 0;
        side.setDesign((side.design() + 1) % designs.size());
        return CHISEL_EFFORT;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return designs.get(design % designs.size());
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        if (!hasBase) return surface(design);
        return face == Face.FRONT ? FittingCover.onBase(surface(design)) : holder(design);
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return hasBase ? List.of(FittingCover.BASE) : surface(design);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        if (designs.size() > 1) lines.accept(line("chisel"));
    }
}
