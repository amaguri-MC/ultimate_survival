package amaguri.ultimatesurvival;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/** チャレンジの記録（プレイヤーごと・永続・死亡しても残る）。 */
public final class Stats {
	public static final String WATER_DRUNK = "water_drunk";
	public static final String STOMACH = "stomach";
	public static final String HEATSTROKE = "heatstroke";
	public static final String HYPOTHERMIA = "hypothermia";
	public static final String FIRES_LIT = "fires_lit";
	public static final String MINIGAMES_WON = "minigames_won";

	private static final Codec<Map<String, Integer>> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
		.xmap(m -> (Map<String, Integer>) new HashMap<>(m), m -> m);

	public static final AttachmentType<Map<String, Integer>> TYPE = AttachmentRegistry.<Map<String, Integer>>builder()
		.persistent(CODEC)
		.copyOnDeath()
		.initializer(HashMap::new)
		.buildAndRegister(UltimateSurvival.id("stats"));

	private Stats() {}

	public static void add(Player p, String key, int n) {
		Map<String, Integer> m = new HashMap<>(p.getAttachedOrCreate(TYPE));
		m.merge(key, n, Integer::sum);
		p.setAttached(TYPE, m);
	}

	public static int get(Player p, String key) {
		return p.getAttachedOrCreate(TYPE).getOrDefault(key, 0);
	}

	public static Map<String, Integer> all(Player p) {
		return new HashMap<>(p.getAttachedOrCreate(TYPE));
	}

	public static void reset(Player p) {
		p.setAttached(TYPE, new HashMap<>());
	}

	public static void init() {}
}
