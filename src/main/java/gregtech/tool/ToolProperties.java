package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.material.MaterialForm;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How one kind of tool behaves, no matter what it is made of. {@link ToolTypes} has one for each kind.
 *
 * <p>Wear is in hundredths of what vanilla would call one point of durability. That is fine enough for a hammer to lose
 * a quarter of a point per block.
 *
 * @param headForm             the form that goes onto a rod to make the tool, or empty if it is crafted in one piece
 * @param materialAmount       how much material the tool contains, which decides how much scrap it leaves
 * @param allowsHead           whether a head of a material works. A wooden hammer, for example, would be another tool
 * @param mineable             the blocks it is the right tool for. It cannot break any others at all
 * @param wear                 what using it costs
 * @param attackDamage         damage on top of that of a bare hand and of the material
 * @param baseQuality          mining levels on top of that of the head, which do not make it hit harder
 * @param speedMultiplier      how fast it mines compared to a plain tool of the same material
 * @param speedRules           exceptions for some blocks; the first that applies counts
 * @param durabilityMultiplier durability compared to a plain tool of the same material
 * @param exhaustionPerHit     food exhaustion for each creature hit, on top of vanilla's 0.1
 * @param recoveryFactor       how much longer than usual a creature is untouchable after a hit
 * @param effects              special effects that a tool either has or not
 * @param rightClicks          what a right click does to blocks
 * @param placings             what it takes from the inventory and puts down instead of itself; the first that works counts
 * @param useSound             what is heard when it does something to a block
 * @param sounds               what is heard while it works
 * @param layers               the pictures it is drawn with, from back to front
 * @param enchantedAs          which lists of enchantments of its material it gets, see {@link ToolEnchantments}
 */
public record ToolProperties(
        Optional<MaterialForm> headForm, long materialAmount, Predicate<Material> allowsHead, TagKey<Block> mineable,
        Wear wear, float attackDamage, int baseQuality, float speedMultiplier, List<SpeedRule> speedRules, float durabilityMultiplier,
        float exhaustionPerHit, float recoveryFactor, List<Effect> effects, List<RightClick> rightClicks, List<Predicate<UseOnContext>> placings,
        Supplier<SoundEvent> useSound, Sounds sounds, List<ToolLayer> layers, Set<Use> enchantedAs) {

    /**
     * @param perBlock      for a block of hardness 1; harder blocks cost more in proportion
     * @param perConversion for each dropped item the tool turns into something else
     * @param perCraft      for each use in a crafting grid
     * @param perHit        for each creature hit
     * @param perUse        for using it on a block at normal effort
     */
    public record Wear(long perBlock, long perConversion, long perCraft, long perHit, long perUse) {}

    /** Changes a block into another one, such as grass into a path. */
    public record RightClick(ItemAbility ability, SoundEvent sound, long wear) {}

    /** What is heard when it breaks a block, hits a creature, is used in a crafting grid and breaks itself. */
    public record Sounds(Supplier<SoundEvent> mining, Supplier<SoundEvent> hitting, Supplier<SoundEvent> crafting, Supplier<SoundEvent> breaking) {
        private static final Supplier<SoundEvent> NOTHING = () -> SoundEvents.EMPTY;
        static final Supplier<SoundEvent> BREAKING = () -> SoundEvents.ITEM_BREAK;
        static final Sounds SILENT = new Sounds(NOTHING, NOTHING, NOTHING, BREAKING);
    }

    public enum Effect {
        /** What it mines goes straight into the inventory. */
        COLLECTS_DROPS,
        /** Hits hurt as if the target had no armour. */
        IGNORES_ARMOR,
        /** Golems take double damage. */
        BREAKS_GOLEMS,
        /** Whoever breaks it does not get tired of it. */
        BREAKS_HARMLESSLY,
        /** Chops down the whole trunk above a block, see {@link Felling}. */
        FELLS_TREES,
        /** Creepers can be hit again three times as soon. */
        MASSACRES_CREEPERS,
        /** Whoever dies of it leaves only a head behind, see {@link Beheading}. */
        BEHEADS,
        /** Puts rubble from the inventory next to liquids, see {@link InventoryPlacing#plugLeak}. Goes before any other right click. */
        PLUGS_LEAKS
    }

    public boolean has(Effect effect) {
        return effects.contains(effect);
    }

    /** The same tool as part of a {@link PocketToolItem}. */
    ToolProperties inPocket(long amount, float durability, ToolLayer picture) {
        return new ToolProperties(Optional.empty(), amount, material -> true, mineable, wear, attackDamage, baseQuality, speedMultiplier, speedRules,
                durability, exhaustionPerHit, recoveryFactor, effects, rightClicks, placings, useSound, sounds, List.of(picture), enchantedAs);
    }

    /** The speed on a block that the tool can mine, compared to its usual one. */
    public float speedFactor(BlockState state) {
        return speedRules.stream().filter(rule -> rule.blocks().test(state)).findFirst().map(SpeedRule::factor).orElse(1F);
    }

    /** A tool that is assembled from a head and a rod. */
    public static Builder withHead(String form, String mineable) {
        MaterialForm head = MaterialCatalog.get().form(form);
        return new Builder(Optional.of(head), head.amount(), mineable);
    }

    /** A tool that is crafted in one piece. */
    public static Builder inOnePiece(long materialAmount, String mineable) {
        return new Builder(Optional.empty(), materialAmount, mineable);
    }

    /** Starts out with what the original gives a tool that says nothing else. */
    public static final class Builder {
        private static final float VANILLA_EXHAUSTION = 0.1F;

        private final Optional<MaterialForm> headForm;
        private final long materialAmount;
        private final TagKey<Block> mineable;
        private final List<SpeedRule> speedRules = new ArrayList<>();
        private final List<RightClick> rightClicks = new ArrayList<>();
        private List<Predicate<UseOnContext>> placings = List.of();
        private Predicate<Material> allowsHead = material -> true;
        private Wear wear = new Wear(100, 100, 100, 100, 100);
        private float attackDamage = 1;
        private int baseQuality;
        private float speedMultiplier = 1;
        private float durabilityMultiplier = 1;
        private float exhaustionPerHit = 0.3F - VANILLA_EXHAUSTION;
        private float recoveryFactor = 1;
        private List<Effect> effects = List.of();
        private Supplier<SoundEvent> useSound = () -> SoundEvents.EMPTY;
        private Sounds sounds = Sounds.SILENT;
        private Set<Use> enchantedAs = Set.of(Use.TOOL);

        private Builder(Optional<MaterialForm> headForm, long materialAmount, String mineable) {
            this.headForm = headForm;
            this.materialAmount = materialAmount;
            this.mineable = TagKey.create(Registries.BLOCK, GregTech.id("mineable/" + mineable));
        }

        public Builder heads(Predicate<Material> allowed) {
            allowsHead = allowed;
            return this;
        }

        public Builder wear(long perBlock, long perConversion, long perCraft, long perHit, long perUse) {
            wear = new Wear(perBlock, perConversion, perCraft, perHit, perUse);
            return this;
        }

        public Builder damage(float damage) {
            attackDamage = damage;
            return this;
        }

        public Builder quality(int levels) {
            baseQuality = levels;
            return this;
        }

        public Builder speed(float multiplier) {
            speedMultiplier = multiplier;
            return this;
        }

        public Builder speedOn(Predicate<BlockState> blocks, float factor) {
            speedRules.add(new SpeedRule(blocks, factor));
            return this;
        }

        public Builder durability(float multiplier) {
            durabilityMultiplier = multiplier;
            return this;
        }

        /** @param perHit the original's number, which includes what vanilla takes */
        public Builder exhaustion(float perHit) {
            exhaustionPerHit = perHit - VANILLA_EXHAUSTION;
            return this;
        }

        public Builder recovery(float factor) {
            recoveryFactor = factor;
            return this;
        }

        public Builder effects(Effect... values) {
            effects = List.of(values);
            return this;
        }

        public Builder rightClick(ItemAbility ability, SoundEvent sound, long wearPerUse) {
            rightClicks.add(new RightClick(ability, sound, wearPerUse));
            return this;
        }

        /** Called on the server only, and only with a player. */
        @SafeVarargs
        public final Builder places(Predicate<UseOnContext>... values) {
            placings = List.of(values);
            return this;
        }

        public Builder useSound(Supplier<SoundEvent> sound) {
            useSound = sound;
            return this;
        }

        public Builder sounds(Supplier<SoundEvent> mining, Supplier<SoundEvent> hitting, Supplier<SoundEvent> crafting) {
            sounds = new Sounds(mining, hitting, crafting, sounds.breaking());
            return this;
        }

        public Builder craftingSound(Supplier<SoundEvent> crafting) {
            return sounds(sounds.mining(), sounds.hitting(), crafting);
        }

        public Builder breakingSound(Supplier<SoundEvent> breaking) {
            sounds = new Sounds(sounds.mining(), sounds.hitting(), sounds.crafting(), breaking);
            return this;
        }

        /** What the original's tool stats say about {@code isMiningTool}, {@code isWeapon} and {@code isRangedWeapon}. */
        public Builder enchantedAs(Use... uses) {
            enchantedAs = uses.length == 0 ? Set.of() : Set.copyOf(EnumSet.of(uses[0], uses));
            return this;
        }

        public ToolProperties drawnWith(ToolLayer... layers) {
            return new ToolProperties(headForm, materialAmount, allowsHead, mineable, wear, attackDamage, baseQuality, speedMultiplier,
                    List.copyOf(speedRules), durabilityMultiplier, exhaustionPerHit, recoveryFactor, effects,
                    List.copyOf(rightClicks), placings, useSound, sounds, List.of(layers), enchantedAs);
        }
    }
}
