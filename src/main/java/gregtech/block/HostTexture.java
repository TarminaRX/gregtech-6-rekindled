package gregtech.block;

import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;

/** The textures of the ground around an ore, such as {@code minecraft:block/stone}. */
public record HostTexture(ResourceLocation top, ResourceLocation bottom, ResourceLocation side) {

    /** A vanilla block that looks the same from all sides. */
    static HostTexture vanilla(String name) {
        ResourceLocation texture = vanillaTexture(name);
        return new HostTexture(texture, texture, texture);
    }

    /** A vanilla block with its own textures for the top and the bottom. */
    static HostTexture vanillaColumn(String name) {
        return new HostTexture(vanillaTexture(name + "_top"), vanillaTexture(name + "_bottom"), vanillaTexture(name));
    }

    /** One of this mod's own rocks. */
    static HostTexture rock(RockType rock, RockShape shape) {
        ResourceLocation texture = GregTech.id("block/" + rock.blockPath(shape));
        return new HostTexture(texture, texture, texture);
    }

    /** Any other block of this mod that looks the same from all sides. */
    static HostTexture own(String name) {
        ResourceLocation texture = GregTech.id("block/" + name);
        return new HostTexture(texture, texture, texture);
    }

    private static ResourceLocation vanillaTexture(String name) {
        return ResourceLocation.withDefaultNamespace("block/" + name);
    }
}
