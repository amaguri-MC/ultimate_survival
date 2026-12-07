package amaguri.ultimatesurvival.voice;

import amaguri.ultimatesurvival.net.VoiceBreathPayload;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * SVC 専用クラス。Simple Voice Chat の型を触るのは UsVoicePlugin とこのクラスだけ。
 * VoiceInit など他のクラスは、FabricLoader.isModLoaded("voicechat") が true のときにだけこのクラスの static メソッドを呼ぶ
 * （引数・戻り値は MC と Java の型だけ）。
 */
final class VoiceBridge {
	private VoiceBridge() {}

	private static final class PlayerVoice {
		final OpusDecoder decoder;
		final BreathAggregator agg = new BreathAggregator();

		PlayerVoice(OpusDecoder decoder) {
			this.decoder = decoder;
		}
	}

	private static final Map<UUID, PlayerVoice> VOICES = new ConcurrentHashMap<>();
	private static volatile VoicechatServerApi serverApi;

	static void onInitialize(VoicechatApi api) {
		if (api instanceof VoicechatServerApi s) serverApi = s;
	}

	/** その人のボイスチャットが使えるか（接続済み・無効化していない）。 */
	static boolean isAvailable(ServerPlayer player) {
		VoicechatServerApi api = serverApi;
		if (api == null) return false;
		try {
			VoicechatConnection c = api.getConnectionOf(player.getUUID());
			return c != null && c.isConnected() && !c.isDisabled();
		} catch (Throwable t) {
			return false;
		}
	}

	/** 音声スレッドで呼ばれる。 */
	static void onMicrophone(MicrophonePacketEvent e) {
		VoicechatConnection conn = e.getSenderConnection();
		if (conn == null || conn.getPlayer() == null) return;
		Object mc = conn.getPlayer().getPlayer();
		if (!(mc instanceof ServerPlayer player)) return;
		UUID id = player.getUUID();
		if (!VoiceState.isActive(id)) {
			close(id);
			return;
		}
		if (e.getVoicechat() instanceof VoicechatServerApi s) serverApi = s;
		byte[] data = e.getPacket().getOpusEncodedData();
		PlayerVoice pv = VOICES.get(id);
		if (data == null || data.length == 0) {
			// 話し終わり（送信停止）
			if (pv != null) synchronized (pv) {
				pv.decoder.resetState();
				pv.agg.reset();
			}
			return;
		}
		if (pv == null) {
			pv = new PlayerVoice(e.getVoicechat().createDecoder());
			VOICES.put(id, pv);
		}
		BreathAggregator.Report r;
		BreathAnalyzer.Frame last;
		synchronized (pv) {
			if (pv.decoder.isClosed()) return;
			short[] pcm = pv.decoder.decode(data);
			r = pv.agg.feed(pcm);
			last = pv.agg.last();
		}
		long now = System.currentTimeMillis();
		VoiceState.LAST.put(id, new VoiceState.Seen(last, now));
		if (r != null && VoiceState.BLOWING.contains(id)) {
			MinecraftServer server = VoiceState.server;
			if (server == null) return;
			VoiceBreathPayload payload = new VoiceBreathPayload(true, r.level(), r.breath());
			server.execute(() -> {
				if (!player.hasDisconnected()) ServerPlayNetworking.send(player, payload);
			});
		}
	}

	private static void close(UUID id) {
		PlayerVoice pv = VOICES.remove(id);
		if (pv == null) return;
		synchronized (pv) {
			if (!pv.decoder.isClosed()) pv.decoder.close();
		}
	}

	/** サーバースレッドから約1秒ごとに。もう使っていない人の decoder を閉じる。 */
	static void sweep() {
		Iterator<UUID> it = VOICES.keySet().iterator();
		while (it.hasNext()) {
			UUID id = it.next();
			if (!VoiceState.isActive(id)) close(id);
		}
	}
}
