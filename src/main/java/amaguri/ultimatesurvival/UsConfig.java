package amaguri.ultimatesurvival;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** 数値の正本（agent/SPEC.md と同じ）。tick は 1/20 秒。 */
public final class UsConfig {
	private UsConfig() {}

	public static final int DAY_TICKS = 24000;

	// ===== チャレンジ =====
	public static final int CHALLENGE_DAYS = 7;
	public static final long START_TIME_OF_DAY = 1000L;

	// ===== 採取 =====
	public static final float FIBER_FROM_GRASS = 0.50f;
	public static final float STICK_FROM_LEAVES = 0.30f;
	public static final float FLINT_FROM_GRAVEL = 0.35f;
	public static final float PEBBLE_PICK_CHANCE = 0.50f;
	public static final int PEBBLE_PICK_COOLDOWN = 20;

	// ===== ミニゲーム =====
	public static final float BASE_DIFFICULTY = 0.3f;
	public static final float DULL_DIFFICULTY_BONUS = 0.3f;
	public static final float RAIN_STRIKE_DIFFICULTY_BONUS = 0.3f;
	public static final int MINIGAME_TIMEOUT_TICKS = 20 * 120;

	// ===== 素材の数 =====
	public static final int KNAP_PEBBLES = 2;
	public static final int TWIST_FIBERS = 3;
	public static final int SPLIT_FIREWOOD_OUT = 4;
	public static final int SPEAR_STICKS = 2;
	public static final int KNEAD_CLAY = 4;
	public static final int FILTER_FIBERS = 2;
	public static final int BED_FIBERS = 8;
	public static final int BED_STICKS = 4;
	public static final int LAY_FIREWOOD = 3;
	public static final int LAY_KINDLING = 2;
	public static final int BATON_LOG_FIREWOOD_OUT = 2;
	public static final int BATON_KINDLING_OUT = 3;
	public static final int BATON_HITS_LOG = 5;
	public static final int BATON_HITS_FIREWOOD = 3;

	// ===== ナイフ =====
	public static final int KNIFE_DURABILITY = 300;
	public static final int KNIFE_SHARP_MAX = 100;
	public static final int KNIFE_USE_SHARP_LOSS = 3;
	public static final int KNIFE_USE_DUR_LOSS = 1;
	public static final int KNIFE_DULL_BELOW = 30;
	public static final int SHARPEN_GAIN = 35;
	public static final int SHARPEN_DUR_LOSS = 4;
	public static final int BATON_LOG_SHARP_LOSS = 5;
	public static final int BATON_LOG_DUR_LOSS = 3;

	// ===== 道具の耐久 =====
	public static final int BOW_DRILL_DURABILITY = 12;
	public static final int WATER_FILTER_USES = 10;

	// ===== 火 =====
	public static final float FLINT_BREAK_CHANCE = 0.10f;
	public static final int STRIKE_CATCH_PERCENT = 30;
	public static final int STRIKE_CATCH_PERCENT_RAIN = 10;
	public static final int EMBER_TICKS = 20 * 20;
	public static final int TEEPEE_CATCH_BONUS = 10;
	public static final int FUEL_START_TEEPEE = 20 * 60 * 3;
	public static final int FUEL_START_CABIN = 20 * 60 * 5;
	public static final int FUEL_PER_FIREWOOD = 20 * 60 * 3;
	public static final int FUEL_MAX = 20 * 60 * 12;
	public static final int FUEL_RAIN_MULT = 2;
	public static final int COOK_RAW_POT_TICKS = 20 * 60;
	public static final int COOK_BOIL_RAW_TICKS = 20 * 30;
	public static final int COOK_BOIL_FILTERED_TICKS = 20 * 20;

	// ===== 渇き =====
	public static final float THIRST_MAX = 100f;
	public static final float THIRST_DRAIN_PER_TICK = THIRST_MAX / DAY_TICKS;
	public static final float THIRST_SPRINT_MULT = 2f;
	public static final float THIRST_HOT_MULT = 1.5f;
	public static final float THIRST_STOMACH_MULT = 3f;
	public static final float THIRST_HEATSTROKE_MULT = 2f;
	public static final float THIRST_NO_SPRINT_BELOW = 20f;
	public static final int THIRST_DAMAGE_INTERVAL = 20 * 10;
	public static final float THIRST_DAMAGE = 1f;
	public static final float HAND_SIP = 6f;
	public static final float POT_DRINK = 35f;
	public static final float SICK_RAW = 0.60f;
	public static final float SICK_FILTERED = 0.30f;
	public static final float SICK_BOILED = 0.00f;

	// ===== 腹痛 =====
	public static final int STOMACH_TICKS = 20 * 60 * 5;
	public static final int STOMACH_EXTEND = 20 * 150;
	public static final int STOMACH_MAX = 20 * 60 * 10;
	public static final float STOMACH_HUNGER_MULT = 3f;
	public static final int STOMACH_NAUSEA_INTERVAL = 20 * 60;
	public static final int STOMACH_NAUSEA_TICKS = 20 * 8;
	public static final float VOMIT_CHANCE_PER_MIN = 0.25f;
	public static final float VOMIT_THIRST = 15f;
	public static final int VOMIT_FOOD = 3;
	public static final float SICK_RAW_MEAT = 0.70f;
	public static final float SICK_RAW_CHICKEN = 0.90f;
	public static final float SICK_RAW_FISH = 0.50f;
	public static final float SICK_ROTTEN = 1.00f;

	// ===== 体温 =====
	public static final float TEMP_MAX = 100f;
	public static final float HEAT_PER_SEC = 100f / 480f;
	public static final float HEAT_HOT_BIOME_MULT = 8f / 3f;   // 気温1.5以上
	public static final float HEAT_WARM_BIOME_MULT = 1.5f;     // 気温1.0以上
	public static final float HOT_BIOME_TEMP = 1.5f;
	public static final float WARM_BIOME_TEMP = 1.0f;
	public static final float COLD_BIOME_TEMP = 0.3f;
	public static final float HEAT_HAT_MULT = 0.5f;
	public static final float HEAT_THIRSTY_MULT = 1.5f;
	public static final float HEAT_THIRSTY_BELOW = 30f;
	public static final float COLD_NIGHT_PER_SEC = 100f / 600f;
	public static final float COLD_BIOME_NIGHT_MULT = 2f;
	public static final float COLD_BIOME_DAY_PER_SEC = 100f / 900f;
	public static final float COLD_RAIN_MULT = 1.5f;
	public static final float COLD_WET_MULT = 1.5f;
	public static final float COLD_PER_LEATHER = 0.15f;
	public static final float TEMP_RECOVER_PER_SEC = 0.5f;
	public static final float WATER_COOL_PER_SEC = 0.5f;
	public static final float FIRE_WARM_PER_SEC = 1.0f;
	public static final float FIRE_WARM_CAP = 20f;
	public static final int FIRE_WARM_RADIUS = 4;
	public static final float STAGE1 = 40f, STAGE2 = 70f, STAGE3 = 100f;
	public static final int TEMP_DAMAGE_INTERVAL = 20 * 5;
	public static final float TEMP_DAMAGE = 1f;

	/** 石系ブロック（石ころ拾い・打ち欠きの台・研ぐ台）。 */
	public static boolean isStoneLike(BlockState s) {
		Block b = s.getBlock();
		return b == Blocks.STONE || b == Blocks.COBBLESTONE || b == Blocks.ANDESITE || b == Blocks.DIORITE
			|| b == Blocks.GRANITE || b == Blocks.DEEPSLATE || b == Blocks.COBBLED_DEEPSLATE || b == Blocks.TUFF
			|| b == Blocks.SANDSTONE || b == Blocks.MOSSY_COBBLESTONE;
	}
}
