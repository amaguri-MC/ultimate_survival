package amaguri.ultimatesurvival.craft;

import amaguri.ultimatesurvival.UsConfig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** MC に依存しない（または軽い）判定・計算の純粋関数。ゲームテストで確かめる。 */
public final class CraftRules {
	private CraftRules() {}

	/** r は [0,1) の乱数。chance 未満なら当たり。 */
	public static boolean roll(float chance, float r) {
		return r < chance;
	}

	public static boolean hasEnough(int have, int need) {
		return have >= need;
	}

	/** クールダウン済みか。last<0 は未使用、now<last（世界の読み直し）は解除扱い。 */
	public static boolean cooldownReady(long now, long last, int cooldown) {
		return last < 0 || now < last || now - last >= cooldown;
	}

	public static boolean isGrassPlant(Block b) {
		return b == Blocks.SHORT_GRASS || b == Blocks.TALL_GRASS || b == Blocks.FERN || b == Blocks.LARGE_FERN;
	}

	/** ナイフのなまくら補正込みの難易度（0〜1）。 */
	public static float carveDifficulty(boolean dull) {
		float d = UsConfig.BASE_DIFFICULTY + (dull ? UsConfig.DULL_DIFFICULTY_BONUS : 0f);
		return Math.max(0f, Math.min(1f, d));
	}

	public static boolean isDullSharp(int sharp) {
		return sharp < UsConfig.KNIFE_DULL_BELOW;
	}

	public static String sharpLine(int sharp) {
		return "切れ味 " + sharp + "/" + UsConfig.KNIFE_SHARP_MAX;
	}

	public static String dullLine() {
		return "なまくら";
	}
}
