package amaguri.ultimatesurvival;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** 鋼のナイフの切れ味（custom_data "sharp"、0〜100、未設定は100）と耐久（バニラ）。 */
public final class KnifeData {
	private static final String KEY = "sharp";

	private KnifeData() {}

	public static boolean isKnife(ItemStack stack) {
		return stack.is(UsItems.STEEL_KNIFE);
	}

	public static int getSharp(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return UsConfig.KNIFE_SHARP_MAX;
		return data.copyTag().getIntOr(KEY, UsConfig.KNIFE_SHARP_MAX);
	}

	public static void setSharp(ItemStack stack, int value) {
		int v = Math.max(0, Math.min(UsConfig.KNIFE_SHARP_MAX, value));
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(KEY, v));
	}

	public static boolean isDull(ItemStack stack) {
		return getSharp(stack) < UsConfig.KNIFE_DULL_BELOW;
	}

	/** なまくらなら difficulty に足す量。 */
	public static float knifeDifficultyBonus(ItemStack stack) {
		return isDull(stack) ? UsConfig.DULL_DIFFICULTY_BONUS : 0f;
	}

	/** 手のナイフをすり減らす（切れ味を下げ、耐久を削る。耐久が尽きたら壊れる）。 */
	public static void wear(ServerPlayer player, InteractionHand hand, int sharpLoss, int durLoss) {
		ItemStack stack = player.getItemInHand(hand);
		if (!isKnife(stack)) return;
		if (sharpLoss != 0) setSharp(stack, getSharp(stack) - sharpLoss);
		if (durLoss > 0) stack.hurtAndBreak(durLoss, player, hand);
	}
}
