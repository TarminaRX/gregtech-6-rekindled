package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.projectile.Projectiles;
import gregtech.tool.gun.GunType;
import gregtech.tool.gun.Guns;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Names and texts of guns, bullets and arrows. The models of guns come with those of all tools, see {@link ToolAssets}. */
final class GunAssets {
    private GunAssets() {}

    static void addNamesTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        for (GunType type : GunType.values()) {
            String key = Guns.of(type).get().getDescriptionId();
            names.addProperty(key, type.englishName());
            names.addProperty(key + ".tooltip", type.description());
        }
        names.addProperty("tooltip.gregtech.gun.reload", "Sneak Rightclick to Unload/Reload");
        names.addProperty("tooltip.gregtech.bullet_damage", "Bullet Damage: \u00a7c%s Hearts");
        names.addProperty("death.attack.gregtech.bullet", "%1$s got shot by %2$s");
        names.addProperty("death.attack.gregtech.bullet.material", "%1$s got killed by %2$s shooting a Bullet made of %3$s");
        names.addProperty(Projectiles.ARROW.get().getDescriptionId(), "Arrow");
        GeneratedPack.addEnglishNames(files, names);
    }
}
