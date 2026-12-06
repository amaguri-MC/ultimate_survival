package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.UltimateSurvival;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** レベルごとの火の状態：焚き火の残り燃料（位置→tick）と、火種の期限（位置→gameTime）。 */
public class FireData extends SavedData {
	public static final Codec<FireData> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("fuel", Map.of()).forGetter(d -> toStringKeys(d.fuel)),
		Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ember", Map.of()).forGetter(d -> toStringKeys(d.ember))
	).apply(i, FireData::new));

	public static final SavedDataType<FireData> TYPE = new SavedDataType<>(
		UltimateSurvival.id("fire"), FireData::new, CODEC, DataFixTypes.LEVEL);

	private final Map<Long, Integer> fuel = new HashMap<>();
	private final Map<Long, Long> ember = new HashMap<>();

	/** 吹いている最中の火種（位置→この gameTime まで）。保存しない（再起動ならセッションも消えるため）。 */
	private final Map<Long, Long> blowing = new HashMap<>();

	public FireData() {}

	public boolean isBlowing(BlockPos pos, long now) {
		return blowing.getOrDefault(pos.asLong(), -1L) > now;
	}

	public void setBlowing(BlockPos pos, long until) {
		blowing.put(pos.asLong(), until);
	}

	public void clearBlowing(BlockPos pos) {
		blowing.remove(pos.asLong());
	}

	private FireData(Map<String, Integer> fuel, Map<String, Long> ember) {
		for (Map.Entry<String, Integer> e : fuel.entrySet()) {
			try { this.fuel.put(Long.parseLong(e.getKey()), e.getValue()); } catch (NumberFormatException ignored) {}
		}
		for (Map.Entry<String, Long> e : ember.entrySet()) {
			try { this.ember.put(Long.parseLong(e.getKey()), e.getValue()); } catch (NumberFormatException ignored) {}
		}
	}

	private static <V> Map<String, V> toStringKeys(Map<Long, V> m) {
		Map<String, V> out = new HashMap<>();
		for (Map.Entry<Long, V> e : m.entrySet()) out.put(Long.toString(e.getKey()), e.getValue());
		return out;
	}

	public static FireData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	// ===== 燃料 =====
	/** 登録が無ければ -1。 */
	public int getFuel(BlockPos pos) {
		return fuel.getOrDefault(pos.asLong(), -1);
	}

	public void setFuel(BlockPos pos, int ticks) {
		fuel.put(pos.asLong(), ticks);
		setDirty();
	}

	public void removeFuel(BlockPos pos) {
		if (fuel.remove(pos.asLong()) != null) setDirty();
	}

	public List<Long> fuelKeys() {
		return new ArrayList<>(fuel.keySet());
	}

	// ===== 火種 =====
	/** 登録が無ければ -1。 */
	public long getEmberExpiry(BlockPos pos) {
		return ember.getOrDefault(pos.asLong(), -1L);
	}

	public void setEmberExpiry(BlockPos pos, long gameTime) {
		ember.put(pos.asLong(), gameTime);
		setDirty();
	}

	public void removeEmber(BlockPos pos) {
		if (ember.remove(pos.asLong()) != null) setDirty();
	}

	public List<Long> emberKeys() {
		return new ArrayList<>(ember.keySet());
	}
}
