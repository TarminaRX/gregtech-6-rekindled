package gregtech.projectile;

import gregtech.item.MaterialItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Optional;

/**
 * The forms of material that fly, with the numbers that the original's {@code Loader_Items} gives each {@code PrefixItemProjectile}.
 *
 * <p>An arrow or bullet without a head, of the material "Empty", is no projectile at all.
 *
 * @param speed            how much faster than a plain arrow it leaves a bow or a dispenser
 * @param precision        how far a dispenser scatters it
 * @param dispensable      whether a dispenser shoots it rather than dropping it
 * @param stabbing         whether hitting something with it in the hand counts the enchantments on it
 * @param lootingMultiplier the looting of the material on ammunition, multiplied by this
 */
public enum ProjectileForm {
    WOODEN_ARROW("arrowGtWood", ProjectileKind.ARROW, 1.00F, 6.00F, true, true, 1),
    PLASTIC_ARROW("arrowGtPlastic", ProjectileKind.ARROW, 1.50F, 6.00F, true, true, 2),
    SMALL_BULLET("bulletGtSmall", ProjectileKind.BULLET_SMALL, 1.50F, 3.00F, false, false, 1),
    MEDIUM_BULLET("bulletGtMedium", ProjectileKind.BULLET_MEDIUM, 1.75F, 2.50F, false, false, 2),
    LARGE_BULLET("bulletGtLarge", ProjectileKind.BULLET_LARGE, 2.00F, 2.00F, false, false, 3);

    public static final String EMPTY = "Empty";

    private final String formName;
    private final ProjectileKind kind;
    private final float speed;
    private final float precision;
    private final boolean dispensable;
    private final boolean stabbing;
    private final int lootingMultiplier;

    ProjectileForm(String formName, ProjectileKind kind, float speed, float precision, boolean dispensable, boolean stabbing, int lootingMultiplier) {
        this.formName = formName;
        this.kind = kind;
        this.speed = speed;
        this.precision = precision;
        this.dispensable = dispensable;
        this.stabbing = stabbing;
        this.lootingMultiplier = lootingMultiplier;
    }

    public MaterialForm form() {
        return MaterialCatalog.get().form(formName);
    }

    public String formName() {
        return formName;
    }

    public ProjectileKind kind() {
        return kind;
    }

    public float speed() {
        return speed;
    }

    public float precision() {
        return precision;
    }

    public boolean dispensable() {
        return dispensable;
    }

    public boolean stabbing() {
        return stabbing;
    }

    public int lootingMultiplier() {
        return lootingMultiplier;
    }

    public boolean isBullet() {
        return kind != ProjectileKind.ARROW;
    }

    /** The form of a stack, whether it has a head or not. */
    public static Optional<ProjectileForm> formOf(ItemStack stack) {
        if (!(stack.getItem() instanceof MaterialItem item)) return Optional.empty();
        return of(item.form());
    }

    public static Optional<ProjectileForm> of(MaterialForm material) {
        String name = material.name();
        return Arrays.stream(values()).filter(form -> form.formName.equals(name)).findFirst();
    }

    /** The material of a stack that can be shot as this kind, or empty. The original's {@code hasProjectile}. */
    public static Optional<Material> projectile(ItemStack stack, ProjectileKind kind) {
        return formOf(stack).filter(form -> kind == null || form.kind == kind)
                .map(form -> ((MaterialItem) stack.getItem()).material())
                .filter(material -> !material.name().equals(EMPTY));
    }

    /** Whether a stack can be shot as this kind at all. */
    public static boolean isProjectile(ItemStack stack, ProjectileKind kind) {
        return projectile(stack, kind).isPresent();
    }
}
