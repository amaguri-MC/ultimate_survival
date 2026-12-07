package amaguri.ultimatesurvival;

import amaguri.ultimatesurvival.net.MinigameResultPayload;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * ミニゲームのセッション管理（サーバー側）。1人1セッション。
 * start で画面を開かせ、クライアントの結果で cb を呼ぶ。新しい start は古いセッションを捨てる（cb は呼ばない）。
 * 成功が minMillis より早いときは失敗扱い。タイムアウトは失敗として cb を呼ぶ。
 */
public final class Minigames {
	@FunctionalInterface
	public interface Result {
		void accept(ServerPlayer player, boolean success, float score);
	}

	private record Session(int id, MinigameType type, long startMillis, long startTick, Result cb) {}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static int nextId = 1;
	private static long tickCounter = 0;

	private Minigames() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(MinigameResultPayload.TYPE, (payload, ctx) -> onResult(ctx.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tickCounter++;
			if (tickCounter % 20 != 0 || SESSIONS.isEmpty()) return;
			SESSIONS.entrySet().removeIf(e -> {
				Session s = e.getValue();
				if (tickCounter - s.startTick < UsConfig.MINIGAME_TIMEOUT_TICKS) return false;
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p != null) safeCall(s, p, false, 0f);
				return true;
			});
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SESSIONS.remove(handler.getPlayer().getUUID()));
	}

	/** ミニゲームを開く。label は画面上部に出す作る物の名前（例「石の斧頭」）。 */
	public static void start(ServerPlayer player, MinigameType type, float difficulty, int extra, String label, Result cb) {
		int id = nextId++;
		float d = Math.max(0f, Math.min(1f, difficulty));
		SESSIONS.put(player.getUUID(), new Session(id, type, System.currentTimeMillis(), tickCounter, cb));
		ServerPlayNetworking.send(player, new OpenMinigamePayload(id, type.name(), d, extra, label));
	}

	/** 今遊んでいるミニゲームの種類（無ければ null）。 */
	public static MinigameType currentType(ServerPlayer player) {
		Session s = SESSIONS.get(player.getUUID());
		return s == null ? null : s.type;
	}

	public static boolean isPlaying(ServerPlayer player) {
		return SESSIONS.containsKey(player.getUUID());
	}

	private static void onResult(ServerPlayer player, MinigameResultPayload payload) {
		Session s = SESSIONS.get(player.getUUID());
		if (s == null || s.id != payload.session()) return;
		SESSIONS.remove(player.getUUID());
		boolean success = payload.success();
		if (success && System.currentTimeMillis() - s.startMillis < s.type.minMillis) {
			UltimateSurvival.LOGGER.warn("minigame {} finished too fast by {}", s.type, player.getName().getString());
			success = false;
		}
		if (success) Stats.add(player, Stats.MINIGAMES_WON, 1);
		safeCall(s, player, success, Math.max(0f, Math.min(1f, payload.score())));
	}

	private static void safeCall(Session s, ServerPlayer p, boolean success, float score) {
		try {
			s.cb.accept(p, success, score);
		} catch (Exception e) {
			UltimateSurvival.LOGGER.error("minigame callback failed: {}", s.type, e);
		}
	}
}
