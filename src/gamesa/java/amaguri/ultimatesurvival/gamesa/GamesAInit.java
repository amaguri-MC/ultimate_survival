package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.client.MinigameClient;

/** 担当: gamesa。入口（シグネチャは変えない）。クライアントから呼ばれ、7種のミニゲーム画面を登録する。 */
public final class GamesAInit {
	private GamesAInit() {}

	public static void init() {
		MinigameClient.register(MinigameType.KNAP, KnapScreen::new);
		MinigameClient.register(MinigameType.TWIST, TwistScreen::new);
		MinigameClient.register(MinigameType.LASH, LashScreen::new);
		MinigameClient.register(MinigameType.SPLIT, SplitScreen::new);
		MinigameClient.register(MinigameType.CARVE, CarveScreen::new);
		MinigameClient.register(MinigameType.SHARPEN, SharpenScreen::new);
		MinigameClient.register(MinigameType.BATON, BatonScreen::new);
	}
}
