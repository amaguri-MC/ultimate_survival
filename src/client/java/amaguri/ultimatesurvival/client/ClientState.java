package amaguri.ultimatesurvival.client;

import amaguri.ultimatesurvival.net.BodySyncPayload;
import amaguri.ultimatesurvival.net.ChallengeSyncPayload;
import amaguri.ultimatesurvival.net.ResultPayload;
import amaguri.ultimatesurvival.net.TelopPayload;
import amaguri.ultimatesurvival.net.VoiceBreathPayload;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** サーバーから届いた状態の置き場（hud が読む）。クライアントスレッドからだけ触る。 */
public final class ClientState {
	public static BodySyncPayload body = new BodySyncPayload(100f, 0f, 0, 0);
	public static ChallengeSyncPayload challenge = new ChallengeSyncPayload(false, 0, 7, 0, 0f);
	/** 届いた順のテロップ（hud が取り出して表示する）。 */
	public static final Deque<TelopPayload> TELOPS = new ArrayDeque<>();
	/** 記録画面（hud が表示したら null にする）。 */
	public static ResultPayload result = null;
	/** 最後に BodySync を受け取った時刻（ms）。 */
	public static long bodyReceivedAt = 0;
	/** 声で吹く：最後に届いた値と時刻（ms）。BLOW 画面が読む。 */
	public static VoiceBreathPayload breath = new VoiceBreathPayload(false, 0f, false);
	public static long breathReceivedAt = 0;

	private ClientState() {}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BodySyncPayload.TYPE, (p, ctx) -> {
			body = p;
			bodyReceivedAt = System.currentTimeMillis();
		});
		ClientPlayNetworking.registerGlobalReceiver(ChallengeSyncPayload.TYPE, (p, ctx) -> challenge = p);
		ClientPlayNetworking.registerGlobalReceiver(TelopPayload.TYPE, (p, ctx) -> TELOPS.addLast(p));
		ClientPlayNetworking.registerGlobalReceiver(ResultPayload.TYPE, (p, ctx) -> result = p);
		ClientPlayNetworking.registerGlobalReceiver(VoiceBreathPayload.TYPE, (p, ctx) -> {
			breath = p;
			breathReceivedAt = System.currentTimeMillis();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			body = new BodySyncPayload(100f, 0f, 0, 0);
			challenge = new ChallengeSyncPayload(false, 0, 7, 0, 0f);
			TELOPS.clear();
			result = null;
		}));
	}
}
