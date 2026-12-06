package amaguri.ultimatesurvival.fire;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

/** 担当: fire。入口（シグネチャは変えない）。 */
public final class FireInit {
	private FireInit() {}

	public static void init() {
		UseBlockCallback.EVENT.register(FireInteractions::onUseBlock);
		UseItemCallback.EVENT.register(FireInteractions::onUseItem);
		ServerTickEvents.END_LEVEL_TICK.register(FireFuel::tick);
	}
}
