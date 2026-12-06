package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.client.MinigameClient;

/** 担当: gamesb。入口（シグネチャは変えない）。クライアント側で呼ばれる。 */
public final class GamesBInit {
	private GamesBInit() {}

	public static void init() {
		MinigameClient.register(MinigameType.STRIKE, StrikeScreen::new);
		MinigameClient.register(MinigameType.BLOW, BlowScreen::new);
		MinigameClient.register(MinigameType.DRILL, DrillScreen::new);
		MinigameClient.register(MinigameType.KNEAD, KneadScreen::new);
		MinigameClient.register(MinigameType.LAYER, LayerScreen::new);
		MinigameClient.register(MinigameType.FIRELAY, FireLayScreen::new);
	}
}
