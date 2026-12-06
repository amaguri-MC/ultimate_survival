package amaguri.ultimatesurvival.challenge;

import amaguri.ultimatesurvival.UltimateSurvival;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** ワールドに1つのチャレンジ状態（保存される）。 */
public class ChallengeState extends SavedData {
	public static final Codec<ChallengeState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.BOOL.optionalFieldOf("running", false).forGetter(s -> s.running),
		Codec.LONG.optionalFieldOf("start", 0L).forGetter(s -> s.start),
		Codec.INT.optionalFieldOf("last_day", 1).forGetter(s -> s.lastDay),
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("status", Map.of()).forGetter(s -> s.status),
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("days", Map.of()).forGetter(s -> s.days),
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("notified", Map.of()).forGetter(s -> s.notified)
	).apply(i, ChallengeState::new));

	public static final SavedDataType<ChallengeState> TYPE = new SavedDataType<>(
		UltimateSurvival.id("challenge"), ChallengeState::new, CODEC, DataFixTypes.LEVEL);

	private boolean running = false;
	/** 開始時の時計の通算tick。 */
	private long start = 0L;
	/** 最後にテロップを出した日。 */
	private int lastDay = 1;
	private final Map<String, Integer> status = new HashMap<>();
	private final Map<String, Integer> days = new HashMap<>();
	/** 脱落の大テロップ・記録画面を送り済みのプレイヤー。 */
	private final Map<String, Integer> notified = new HashMap<>();

	public ChallengeState() {}

	private ChallengeState(boolean running, long start, int lastDay, Map<String, Integer> status, Map<String, Integer> days, Map<String, Integer> notified) {
		this.running = running;
		this.start = start;
		this.lastDay = lastDay;
		this.status.putAll(status);
		this.days.putAll(days);
		this.notified.putAll(notified);
	}

	public static ChallengeState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean running() { return running; }
	public long start() { return start; }
	public int lastDay() { return lastDay; }

	public void begin(long startTime) {
		running = true;
		start = startTime;
		lastDay = 1;
		status.clear();
		days.clear();
		notified.clear();
		setDirty();
	}

	public void end() {
		running = false;
		setDirty();
	}

	/** 記録を全部消す（/us stop）。 */
	public void clearAll() {
		running = false;
		status.clear();
		days.clear();
		notified.clear();
		setDirty();
	}

	public void setLastDay(int d) {
		lastDay = d;
		setDirty();
	}

	public int statusOf(UUID id) {
		return status.getOrDefault(id.toString(), ChallengeLogic.STATUS_NONE);
	}

	public int dayOf(UUID id) {
		return days.getOrDefault(id.toString(), 1);
	}

	public void set(UUID id, int st, int day) {
		status.put(id.toString(), st);
		days.put(id.toString(), day);
		setDirty();
	}

	public boolean isNotified(UUID id) {
		return notified.containsKey(id.toString());
	}

	public void markNotified(UUID id) {
		notified.put(id.toString(), 1);
		setDirty();
	}

	public Map<String, Integer> statuses() {
		return status;
	}
}
