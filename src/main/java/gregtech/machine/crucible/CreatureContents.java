package gregtech.machine.crucible;

import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * What is left of a creature that dies in a crucible. Creatures newer than 1.7.10 leave nothing, unless they are a
 * variety of an old one.
 *
 * @param temperature in Kelvin, or empty if it is that of the surroundings
 */
record CreatureContents(List<MaterialAmount> materials, OptionalLong temperature) {
    private static final long BODY = 310;
    private static final long COOL_BODY = 293;
    private static final long SNOW = 263;

    static Optional<CreatureContents> of(Entity entity) {
        return Optional.ofNullable(switch (entity) {
            case Villager villager -> warm(BODY, "SoylentGreen", 2);
            case Witch witch -> warm(BODY, "SoylentGreen", 2);
            case SnowGolem golem -> warm(SNOW, "Snow", 4);
            case IronGolem golem -> dead(units("Iron", 4));
            case WitherSkeleton skeleton -> dead(units("Bone", 1), units("Coal", 1));
            case AbstractSkeleton skeleton -> dead(units("Bone", 1));
            case Zombie zombie -> dead(units("MeatRotten", 1));
            case Cow cow -> warm(BODY, "MeatRaw", 3);
            case AbstractHorse horse -> warm(BODY, "MeatRaw", 3);
            case Pig pig -> warm(BODY, "MeatRaw", 2);
            case Sheep sheep -> warm(BODY, "MeatRaw", 2);
            case Wolf wolf -> warm(BODY, "MeatRaw", 2);
            case Squid squid -> warm(BODY, "MeatRaw", 2);
            case Chicken chicken -> warm(BODY, "MeatRaw", 1);
            case Ocelot ocelot -> warm(BODY, "MeatRaw", 1);
            case Cat cat -> warm(BODY, "MeatRaw", 1);
            case Spider spider -> warm(BODY, "MeatRaw", 1);
            case Silverfish silverfish -> warm(BODY, "MeatRaw", 1);
            case Creeper creeper -> warm(COOL_BODY, "Gunpowder", 1);
            case EnderMan enderman -> warm(COOL_BODY, "EnderPearl", 1);
            default -> null;
        });
    }

    private static CreatureContents warm(long temperature, String material, int units) {
        return new CreatureContents(List.of(units(material, units)), OptionalLong.of(temperature));
    }

    private static CreatureContents dead(MaterialAmount... materials) {
        return new CreatureContents(List.of(materials), OptionalLong.empty());
    }

    private static MaterialAmount units(String material, int units) {
        return new MaterialAmount(material, units * MaterialUnits.UNIT);
    }
}
