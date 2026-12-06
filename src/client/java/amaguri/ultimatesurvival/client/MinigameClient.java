package amaguri.ultimatesurvival.client;

import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.UltimateSurvival;
import amaguri.ultimatesurvival.net.MinigameResultPayload;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** ミニゲーム画面の登録と、開く要求の受信。 */
public final class MinigameClient {
	private static final Map<MinigameType, Function<OpenMinigamePayload, MinigameScreen>> FACTORIES = new EnumMap<>(MinigameType.class);

	private MinigameClient() {}

	public static void register(MinigameType type, Function<OpenMinigamePayload, MinigameScreen> factory) {
		FACTORIES.put(type, factory);
	}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(OpenMinigamePayload.TYPE, (p, ctx) -> open(p));
	}

	public static void open(OpenMinigamePayload p) {
		MinigameType type = MinigameType.byName(p.gameType());
		Function<OpenMinigamePayload, MinigameScreen> f = type == null ? null : FACTORIES.get(type);
		if (f == null) {
			UltimateSurvival.LOGGER.error("no minigame screen for {}", p.gameType());
			ClientPlayNetworking.send(new MinigameResultPayload(p.session(), false, 0f));
			return;
		}
		Minecraft.getInstance().gui.setScreen(f.apply(p));
	}
}
