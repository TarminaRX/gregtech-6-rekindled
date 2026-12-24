package gregtech.fluid;

import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.GTFluids;
import gregtech.resource.FluidAssets;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class FluidsTest {
    @Test
    void allFluidsOfTheOriginalExist(MinecraftServer server) {
        assertEquals(683, GTFluids.own().size());
        assertSame(Fluids.WATER, GTFluids.get("water"));
        assertSame(Fluids.LAVA, GTFluids.get("lava"));
        assertThrows(IllegalArgumentException.class, () -> GTFluids.get("staem"));
    }

    @Test
    void steamKeepsItsNumbers(MinecraftServer server) {
        Fluid steam = GTFluids.get("steam");
        assertEquals("Steam", GTFluids.definitionOf(steam).orElseThrow().displayName());
        assertEquals(373, steam.getFluidType().getTemperature());
        assertEquals(-1000, steam.getFluidType().getDensity());
        assertTrue(new FluidStack(steam, 1).is(Tags.Fluids.GASEOUS));
        assertTrue(GTFluids.is(steam, "POWER_CONDUCTING"));
        assertFalse(GTFluids.is(Fluids.WATER, "POWER_CONDUCTING"));
        assertTrue(GTFluids.is(Fluids.FLOWING_WATER, "WATER"));
    }

    @Test
    void materialsMeltIntoTheirFluids(MinecraftServer server) {
        var iron = MaterialCatalog.get().material("Iron");
        FluidStack molten = MaterialFluids.stack(iron, MatterState.LIQUID, MaterialUnits.UNIT, Rounding.DOWN);
        assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("molten.iron"), 144), molten));
        assertTrue(MaterialFluids.stack(iron, MatterState.SOLID, MaterialUnits.UNIT, Rounding.DOWN).isEmpty());
        assertEquals(new MaterialAmount("Iron", MaterialUnits.convert(1000, 144, MaterialUnits.UNIT, Rounding.DOWN)),
                MaterialFluids.contentsOfBucket(molten.getFluid()).orElseThrow());
    }

    @Test
    void everyFluidHasATexture(MinecraftServer server) {
        GTFluids.own().forEach(fluid -> {
            var texture = FluidAssets.textureOf(fluid.get().definition());
            String file = "/assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png";
            assertNotNull(FluidsTest.class.getResource(file), file);
        });
    }
}
