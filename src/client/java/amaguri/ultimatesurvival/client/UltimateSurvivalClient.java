package amaguri.ultimatesurvival.client;

import amaguri.ultimatesurvival.bodyclient.BodyClientInit;
import amaguri.ultimatesurvival.gamesa.GamesAInit;
import amaguri.ultimatesurvival.gamesb.GamesBInit;
import amaguri.ultimatesurvival.hud.HudInit;
import net.fabricmc.api.ClientModInitializer;

public class UltimateSurvivalClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientState.register();
		MinigameClient.init();
		GamesAInit.init();
		GamesBInit.init();
		HudInit.init();
		BodyClientInit.init();
	}
}
