package gregexport.launch;

import cpw.mods.fml.common.launcher.FMLServerTweaker;

/** Sets up the class loader exactly as Forge does for a server, then starts the exporter in place of the server. */
public class ExportTweaker extends FMLServerTweaker {
	@Override
	public String getLaunchTarget() {
		return "gregexport.ExportMain";
	}
}
