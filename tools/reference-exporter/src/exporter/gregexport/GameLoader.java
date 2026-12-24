package gregexport;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.server.FMLServerHandler;
import gregapi.GT_API;
import gregapi.api.Abstract_Mod;
import gregapi.data.CS;
import net.minecraft.init.Bootstrap;

/** Registers vanilla content and runs every Forge mod loading phase. No server, world or network is created. */
final class GameLoader {
	private GameLoader() {}

	static void loadEverything() {
		Bootstrap.func_151354_b();
		FMLServerHandler.instance(); // Tells FML which side it is on.
		Loader.instance().loadMods();
		Loader.instance().preinitializeMods();
		Loader.instance().initializeMods();
		checkGregTechFinished();
		runFirstTickCleanup();
	}

	/**
	 * GregTech finishes its data on the first server tick: it unifies furnace and crafting outputs and removes crafting
	 * recipes whose ingredients do not exist. Its handler is called directly, with no server behind it.
	 */
	private static void runFirstTickCleanup() {
		CS.SERVER_TIME = 0;
		GT_API.api_proxy.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
		if (CS.SERVER_TIME != 1) throw new IllegalStateException("GregTech's first tick did not run.");
	}

	private static void checkGregTechFinished() {
		if (Abstract_Mod.sFinalized < Abstract_Mod.sModCountUsingGTAPI)
			throw new IllegalStateException("Only " + Abstract_Mod.sFinalized + " of " + Abstract_Mod.sModCountUsingGTAPI + " GregTech mods finished loading.");
		if (CS.APRIL_FOOLS)
			throw new IllegalStateException("April Fools mode is on, so names would be jokes. Run this on any day but the 1st or 2nd of April.");
	}
}
