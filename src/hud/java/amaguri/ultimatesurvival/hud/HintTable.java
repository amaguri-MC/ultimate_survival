package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 手に持ったアイテムでできること（CONTRACT.md の操作表と同じ内容）。最大2行。 */
final class HintTable {
	private HintTable() {}

	static List<String> hints(ItemStack main, ItemStack off) {
		List<String> l = new ArrayList<>(2);
		if (main.isEmpty()) {
			l.add("スニーク右クリック：石ころ拾い／水をすする");
			l.add("火種の焚き火に右クリック：吹いて火を育てる");
		} else if (main.is(UsItems.PEBBLE)) {
			l.add("石系ブロックに右クリック：打ち欠いて石の斧頭に（" + UsConfig.KNAP_PEBBLES + "個）");
		} else if (main.is(UsItems.PLANT_FIBER)) {
			l.add("右クリック：撚って紐に（" + UsConfig.TWIST_FIBERS + "本）");
			l.add("スニーク右クリック：寝床を作る（" + UsConfig.BED_FIBERS + "本＋棒" + UsConfig.BED_STICKS + "）");
		} else if (main.is(UsItems.CORDAGE)) {
			l.add("右クリック：弓きり式を作る（紐＋棒2＋薪1）");
		} else if (main.is(UsItems.STONE_AXE_HEAD)) {
			l.add("右クリック：石斧を作る（斧頭＋棒1＋紐1）");
		} else if (main.is(UsItems.STEEL_KNIFE)) {
			knife(l, off);
		} else if (main.is(UsItems.FIREWOOD)) {
			l.add("スニーク右クリック：地面に薪を組む（薪" + UsConfig.LAY_FIREWOOD + "＋焚き付け" + UsConfig.LAY_KINDLING + "）");
			l.add("燃えている焚き火に右クリック：薪をくべる（+" + UsConfig.FUEL_PER_FIREWOOD / 1200 + "分）");
		} else if (main.is(UsItems.KINDLING)) {
			l.add("薪を持ってスニーク右クリック：薪組みの材料");
		} else if (main.is(UsItems.FEATHER_STICK)) {
			l.add("組んだ焚き火に右クリック：火口にする");
		} else if (main.is(UsItems.BOW_DRILL)) {
			l.add("火口の焚き火に右クリック：弓きりで火種を起こす");
		} else if (main.is(Items.FLINT)) {
			l.add("オフハンドに持つ：ナイフで火口の焚き火に右クリック");
		} else if (main.is(Items.STICK)) {
			l.add("燃えている焚き火に右クリック：松明に（繊維が要る）");
		} else if (main.is(Items.CLAY_BALL)) {
			l.add("右クリック：こねて生の土器に（" + UsConfig.KNEAD_CLAY + "個）");
		} else if (main.is(UsItems.RAW_CLAY_POT)) {
			l.add("焚き火で" + UsConfig.COOK_RAW_POT_TICKS / 20 + "秒焼くと土器になる");
		} else if (main.is(UsItems.CLAY_POT)) {
			l.add("水に右クリック：水を汲む");
			l.add("スニーク右クリック：ろ過器を作る（砂利・砂・木炭・繊維" + UsConfig.FILTER_FIBERS + "）");
		} else if (main.is(UsItems.WATER_POT_RAW)) {
			l.add("右クリック長押し：飲む（腹痛 " + Math.round(UsConfig.SICK_RAW * 100) + "%）");
		} else if (main.is(UsItems.WATER_POT_FILTERED)) {
			l.add("右クリック長押し：飲む（腹痛 " + Math.round(UsConfig.SICK_FILTERED * 100) + "%）");
		} else if (main.is(UsItems.WATER_POT_BOILED)) {
			l.add("右クリック長押し：飲む（腹痛 " + Math.round(UsConfig.SICK_BOILED * 100) + "%）");
		} else if (main.is(UsItems.WATER_FILTER)) {
			l.add("右クリック：オフハンドの生水の土器をろ過");
		} else if (main.is(UsItems.LEAF_BED)) {
			l.add("地面に置く。夜に素手で右クリック：寝る");
		}
		if (l.isEmpty() && main.is(ItemTags.AXES)) {
			l.add("スニーク右クリック：原木を薪割り（薪" + UsConfig.SPLIT_FIREWOOD_OUT + "本）");
		}
		return l;
	}

	private static void knife(List<String> l, ItemStack off) {
		if (off.is(UsItems.FIREWOOD)) {
			l.add("右クリック：削ってフェザースティックに");
			l.add("スニーク右クリック：棒があれば割って焚き付け（" + UsConfig.BATON_KINDLING_OUT + "本）");
		} else if (off.is(Items.STICK)) {
			l.add("右クリック：削って木の槍に（棒" + UsConfig.SPEAR_STICKS + "本）");
		} else if (off.is(Items.FLINT)) {
			l.add("火口の焚き火に右クリック：火打ち（火花を飛ばす）");
		} else if (off.isEmpty()) {
			l.add("スニーク右クリック：石系ブロックで研ぐ");
			l.add("棒を持って原木にスニーク右クリック：割って薪" + UsConfig.BATON_LOG_FIREWOOD_OUT + "本");
		} else {
			l.add("オフハンドに薪／棒／火打ち石を持って右クリック");
			l.add("オフハンドを空にしてスニーク右クリック：研ぐ・割る");
		}
	}
}
