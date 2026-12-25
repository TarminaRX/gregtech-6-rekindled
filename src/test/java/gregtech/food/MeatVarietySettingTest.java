package gregtech.food;

import gregtech.TestLevels;
import gregtech.config.GTConfig.Server;
import gregtech.config.Setting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** mobs_drop_variety_meats: off, pork stays pork and comes without scraps. */
@ExtendWith(EphemeralTestServerProvider.class)
class MeatVarietySettingTest {
    @Test
    void withoutVarietyPorkStaysPork(MinecraftServer server) {
        assertTrue(kill(server).stream().anyMatch(stack -> !stack.is(Items.PORKCHOP)));
        try (Setting.Restore off = Server.MOBS_DROP_MEAT.set(false)) {
            List<ItemStack> drops = kill(server);
            assertEquals(40, drops.size());
            assertTrue(drops.stream().allMatch(stack -> stack.is(Items.PORKCHOP)));
        }
    }

    private static List<ItemStack> kill(MinecraftServer server) {
        return server.submit(() -> {
            ServerLevel level = TestLevels.overworld(server);
            Pig pig = EntityType.PIG.create(level);
            List<ItemEntity> drops = new ArrayList<>();
            for (int i = 0; i < 40; i++) drops.add(new ItemEntity(level, 0, 0, 0, new ItemStack(Items.PORKCHOP)));
            NeoForge.EVENT_BUS.post(new LivingDropsEvent(pig, level.damageSources().generic(), drops, true));
            return drops.stream().map(ItemEntity::getItem).toList();
        }).join();
    }
}
