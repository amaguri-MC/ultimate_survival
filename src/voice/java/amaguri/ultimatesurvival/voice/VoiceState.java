package amaguri.ultimatesurvival.voice;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;

/** 音声スレッドとサーバースレッドで共有する状態。SVC の型は使わない（SVC が無くても読める）。 */
final class VoiceState {
	private VoiceState() {}

	/** /usvoice を打ってから解析を続ける時間。 */
	static final long DEBUG_MILLIS = 30_000L;

	/** いま BLOW を遊んでいる人（サーバースレッドが毎tick更新、音声スレッドが読む）。 */
	static final Set<UUID> BLOWING = ConcurrentHashMap.newKeySet();
	/** /usvoice の解析期限（System.currentTimeMillis）。 */
	static final Map<UUID, Long> DEBUG_UNTIL = new ConcurrentHashMap<>();
	/** 直近のフレーム解析と時刻（/usvoice 用）。 */
	static final Map<UUID, Seen> LAST = new ConcurrentHashMap<>();

	static volatile MinecraftServer server;

	record Seen(BreathAnalyzer.Frame frame, long atMillis) {}

	static boolean isActive(UUID id) {
		if (BLOWING.contains(id)) return true;
		Long until = DEBUG_UNTIL.get(id);
		return until != null && until > System.currentTimeMillis();
	}
}
