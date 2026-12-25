package gregtech.cover;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** Planks in front of a machine. */
public final class WoodPanelCover extends PanelCover {
    public WoodPanelCover(ResourceLocation texture) {
        super(List.of(List.of(CoverPicture.plain(texture))), true, false);
    }

    @Override
    protected SoundEvent placingSound() {
        return SoundEvents.WOOD_BREAK;
    }

    @Override
    protected SoundEvent removingSound() {
        return SoundEvents.WOOD_BREAK;
    }
}
