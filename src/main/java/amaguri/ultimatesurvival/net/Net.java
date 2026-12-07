package amaguri.ultimatesurvival.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** 通信の型登録（受信処理は各担当・クライアントの ClientState）。 */
public final class Net {
	private Net() {}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(OpenMinigamePayload.TYPE, OpenMinigamePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BodySyncPayload.TYPE, BodySyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChallengeSyncPayload.TYPE, ChallengeSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TelopPayload.TYPE, TelopPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ResultPayload.TYPE, ResultPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(VoiceBreathPayload.TYPE, VoiceBreathPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MinigameResultPayload.TYPE, MinigameResultPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DrinkPayload.TYPE, DrinkPayload.CODEC);
	}
}
