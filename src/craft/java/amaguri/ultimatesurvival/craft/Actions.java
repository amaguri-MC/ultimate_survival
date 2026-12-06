package amaguri.ultimatesurvival.craft;

import amaguri.ultimatesurvival.KnifeData;
import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.Minigames;
import amaguri.ultimatesurvival.UsBlocks;
import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 操作表の craft 行（石ころ拾い・打ち欠き・撚る・縛る・削る・研ぐ・こねる・重ねる）の受付とミニゲーム結果。 */
public final class Actions {
	private static final Map<UUID, Long> LAST_PICK = new HashMap<>();

	private Actions() {}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> handle(player, level, hand, hit));
		UseItemCallback.EVENT.register((player, level, hand) -> handle(player, level, hand, null));
	}

	private static boolean isFire(BlockState s) {
		return s.is(UsBlocks.FIRE_PIT) || s.is(Blocks.CAMPFIRE) || s.is(BlockTags.CAMPFIRES);
	}

	private static void msg(ServerPlayer p, String text) {
		p.sendOverlayMessage(Component.literal(text));
	}

	/** hit が null なら空中への右クリック（UseItemCallback）。 */
	private static InteractionResult handle(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (player.isSpectator()) return InteractionResult.PASS;
		// クライアントでも同じ条件で判定し、合う操作は SUCCESS を返して UseItem の二重送信を止める
		if (!level.isClientSide() && player instanceof ServerPlayer s0 && Minigames.isPlaying(s0)) return InteractionResult.PASS;
		Player sp = player;

		// 焚き火に向けた右クリックは何もしない（空中側でも視線の先を見る）
		BlockState target = null;
		if (hit != null) {
			target = level.getBlockState(hit.getBlockPos());
		} else {
			HitResult hr = sp.pick(sp.blockInteractionRange(), 1.0F, false);
			if (hr instanceof BlockHitResult bhr && hr.getType() == HitResult.Type.BLOCK) {
				if (isFire(level.getBlockState(bhr.getBlockPos()))) return InteractionResult.PASS;
			}
		}
		if (target != null && isFire(target)) return InteractionResult.PASS;

		ItemStack main = sp.getMainHandItem();
		ItemStack off = sp.getOffhandItem();
		boolean sneak = sp.isShiftKeyDown();
		boolean onStone = target != null && UsConfig.isStoneLike(target);

		// 素手＋スニーク＋石系・砂利の上面 → 石ころを拾う
		if (hit != null && sneak && main.isEmpty() && hit.getDirection() == Direction.UP
				&& (onStone || target.is(Blocks.GRAVEL))
				&& level.getFluidState(hit.getBlockPos().above()).isEmpty()) {
			return pickPebble(sp);
		}
		// ナイフ（オフ空）＋スニーク＋石系 → 研ぐ
		if (sneak && onStone && KnifeData.isKnife(main) && off.isEmpty()) {
			return startSharpen(sp);
		}
		if (!sneak) {
			if (onStone && main.is(UsItems.PEBBLE) && Inv.count(sp, UsItems.PEBBLE) >= UsConfig.KNAP_PEBBLES) {
				return startKnap(sp);
			}
			if (main.is(UsItems.PLANT_FIBER) && Inv.count(sp, UsItems.PLANT_FIBER) >= UsConfig.TWIST_FIBERS) {
				return startTwist(sp);
			}
			if (main.is(Items.CLAY_BALL) && Inv.count(sp, Items.CLAY_BALL) >= UsConfig.KNEAD_CLAY) {
				return startKnead(sp);
			}
			if (KnifeData.isKnife(main)) {
				if (off.is(UsItems.FIREWOOD)) return startCarveFeather(sp);
				if (off.is(Items.STICK) && off.getCount() >= UsConfig.SPEAR_STICKS) return startCarveSpear(sp);
			}
		}
		// スニーク問わず：石の斧頭＋棒＋紐 → 石斧、紐＋棒×2＋薪 → 弓きり式
		if (main.is(UsItems.STONE_AXE_HEAD) && Inv.count(sp, Items.STICK) >= 1 && Inv.count(sp, UsItems.CORDAGE) >= 1) {
			return startLashAxe(sp);
		}
		if (main.is(UsItems.CORDAGE) && Inv.count(sp, Items.STICK) >= 2 && Inv.count(sp, UsItems.FIREWOOD) >= 1) {
			return startLashDrill(sp);
		}
		// 土器（砂利・砂・木炭・繊維2）＋スニーク → ろ過器
		if (sneak && main.is(UsItems.CLAY_POT) && hasFilterMaterials(sp)) {
			return startLayer(sp);
		}
		return InteractionResult.PASS;
	}

	// ===== 石ころ拾い =====
	private static InteractionResult pickPebble(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		long now = sp.level().getGameTime();
		Long last = LAST_PICK.get(sp.getUUID());
		if (!CraftRules.cooldownReady(now, last == null ? -1L : last, UsConfig.PEBBLE_PICK_COOLDOWN)) {
			return InteractionResult.SUCCESS;
		}
		LAST_PICK.put(sp.getUUID(), now);
		if (CraftRules.roll(UsConfig.PEBBLE_PICK_CHANCE, sp.getRandom().nextFloat())) {
			Inv.give(sp, UsItems.PEBBLE, 1);
			msg(sp, "石ころを拾った");
		} else {
			msg(sp, "石ころは見つからなかった");
		}
		return InteractionResult.SUCCESS;
	}

	// ===== 打ち欠き：石ころ2 → 石の斧頭（失敗で石ころ1個） =====
	private static InteractionResult startKnap(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.KNAP, UsConfig.BASE_DIFFICULTY, 0, "石の斧頭", (p, ok, score) -> {
			if (Inv.count(p, UsItems.PEBBLE) < UsConfig.KNAP_PEBBLES) {
				msg(p, "石ころが足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.PEBBLE, UsConfig.KNAP_PEBBLES);
				Inv.give(p, UsItems.STONE_AXE_HEAD, 1);
				msg(p, "石の斧頭ができた");
			} else {
				Inv.remove(p, UsItems.PEBBLE, 1);
				msg(p, "石が割れてしまった…（石ころ-1）");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 撚る：植物繊維3 → 紐（失敗で繊維1個） =====
	private static InteractionResult startTwist(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.TWIST, UsConfig.BASE_DIFFICULTY, 0, "植物の紐", (p, ok, score) -> {
			if (Inv.count(p, UsItems.PLANT_FIBER) < UsConfig.TWIST_FIBERS) {
				msg(p, "植物繊維が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.PLANT_FIBER, UsConfig.TWIST_FIBERS);
				Inv.give(p, UsItems.CORDAGE, 1);
				msg(p, "植物の紐ができた");
			} else {
				Inv.remove(p, UsItems.PLANT_FIBER, 1);
				msg(p, "繊維がだめになった…（植物繊維-1）");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 縛る：石の斧頭＋棒＋紐 → 石斧（失敗で紐） =====
	private static InteractionResult startLashAxe(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.LASH, UsConfig.BASE_DIFFICULTY, 0, "石斧", (p, ok, score) -> {
			if (Inv.count(p, UsItems.STONE_AXE_HEAD) < 1 || Inv.count(p, Items.STICK) < 1 || Inv.count(p, UsItems.CORDAGE) < 1) {
				msg(p, "材料が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.STONE_AXE_HEAD, 1);
				Inv.remove(p, Items.STICK, 1);
				Inv.remove(p, UsItems.CORDAGE, 1);
				Inv.give(p, UsItems.STONE_AXE, 1);
				msg(p, "石斧ができた");
			} else {
				Inv.remove(p, UsItems.CORDAGE, 1);
				msg(p, "紐がほどけた…（紐-1）");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 縛る：紐＋棒×2＋薪 → 弓きり式（失敗で何も消えない。extra=1） =====
	private static InteractionResult startLashDrill(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.LASH, UsConfig.BASE_DIFFICULTY, 1, "弓きり式の道具", (p, ok, score) -> {
			if (Inv.count(p, UsItems.CORDAGE) < 1 || Inv.count(p, Items.STICK) < 2 || Inv.count(p, UsItems.FIREWOOD) < 1) {
				msg(p, "材料が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.CORDAGE, 1);
				Inv.remove(p, Items.STICK, 2);
				Inv.remove(p, UsItems.FIREWOOD, 1);
				Inv.give(p, UsItems.BOW_DRILL, 1);
				msg(p, "弓きり式の道具ができた");
			} else {
				msg(p, "うまく縛れなかった…");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 削る：ナイフ＋薪（オフ） → フェザースティック（extra=0） =====
	private static InteractionResult startCarveFeather(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		float d = CraftRules.carveDifficulty(KnifeData.isDull(sp.getMainHandItem()));
		Minigames.start(sp, MinigameType.CARVE, d, 0, "フェザースティック", (p, ok, score) -> {
			if (!KnifeData.isKnife(p.getMainHandItem())) {
				msg(p, "ナイフを持っていない");
				return;
			}
			if (Inv.count(p, UsItems.FIREWOOD) < 1) {
				msg(p, "薪が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.FIREWOOD, 1);
				Inv.give(p, UsItems.FEATHER_STICK, 1);
				msg(p, "フェザースティックができた");
			} else {
				msg(p, "削りすぎた…");
			}
			wearKnife(p);
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 削る：ナイフ＋棒×2（オフ） → 木の槍（extra=1） =====
	private static InteractionResult startCarveSpear(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		float d = CraftRules.carveDifficulty(KnifeData.isDull(sp.getMainHandItem()));
		Minigames.start(sp, MinigameType.CARVE, d, 1, "木の槍", (p, ok, score) -> {
			if (!KnifeData.isKnife(p.getMainHandItem())) {
				msg(p, "ナイフを持っていない");
				return;
			}
			if (Inv.count(p, Items.STICK) < UsConfig.SPEAR_STICKS) {
				msg(p, "棒が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, Items.STICK, UsConfig.SPEAR_STICKS);
				Inv.give(p, UsItems.WOODEN_SPEAR, 1);
				msg(p, "木の槍ができた");
			} else {
				msg(p, "削りすぎた…");
			}
			wearKnife(p);
		});
		return InteractionResult.SUCCESS;
	}

	private static void wearKnife(ServerPlayer p) {
		KnifeData.wear(p, InteractionHand.MAIN_HAND, UsConfig.KNIFE_USE_SHARP_LOSS, UsConfig.KNIFE_USE_DUR_LOSS);
	}

	// ===== 研ぐ：切れ味+35・耐久-4（成功時） =====
	private static InteractionResult startSharpen(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.SHARPEN, UsConfig.BASE_DIFFICULTY, 0, "ナイフ研ぎ", (p, ok, score) -> {
			if (!KnifeData.isKnife(p.getMainHandItem())) {
				msg(p, "ナイフを持っていない");
				return;
			}
			if (ok) {
				KnifeData.wear(p, InteractionHand.MAIN_HAND, -UsConfig.SHARPEN_GAIN, UsConfig.SHARPEN_DUR_LOSS);
				msg(p, "ナイフが研げた");
			} else {
				msg(p, "うまく研げなかった…");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== こねる：粘土玉4 → 生の土器 =====
	private static InteractionResult startKnead(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.KNEAD, UsConfig.BASE_DIFFICULTY, 0, "生の土器", (p, ok, score) -> {
			if (Inv.count(p, Items.CLAY_BALL) < UsConfig.KNEAD_CLAY) {
				msg(p, "粘土玉が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, Items.CLAY_BALL, UsConfig.KNEAD_CLAY);
				Inv.give(p, UsItems.RAW_CLAY_POT, 1);
				msg(p, "生の土器ができた");
			} else {
				msg(p, "形が崩れた…");
			}
		});
		return InteractionResult.SUCCESS;
	}

	// ===== 重ねる：土器＋砂利＋砂＋木炭＋繊維2 → ろ過器 =====
	private static boolean hasFilterMaterials(Player p) {
		return Inv.count(p, UsItems.CLAY_POT) >= 1 && Inv.count(p, Items.GRAVEL) >= 1 && Inv.count(p, Items.SAND) >= 1
			&& Inv.count(p, Items.CHARCOAL) >= 1 && Inv.count(p, UsItems.PLANT_FIBER) >= UsConfig.FILTER_FIBERS;
	}

	private static InteractionResult startLayer(Player player) {
		if (!(player instanceof ServerPlayer sp) || player.level().isClientSide()) return InteractionResult.SUCCESS;
		Minigames.start(sp, MinigameType.LAYER, UsConfig.BASE_DIFFICULTY, 0, "ろ過器", (p, ok, score) -> {
			if (!hasFilterMaterials(p)) {
				msg(p, "材料が足りない");
				return;
			}
			if (ok) {
				Inv.remove(p, UsItems.CLAY_POT, 1);
				Inv.remove(p, Items.GRAVEL, 1);
				Inv.remove(p, Items.SAND, 1);
				Inv.remove(p, Items.CHARCOAL, 1);
				Inv.remove(p, UsItems.PLANT_FIBER, UsConfig.FILTER_FIBERS);
				Inv.give(p, UsItems.WATER_FILTER, 1);
				msg(p, "ろ過器ができた");
			} else {
				msg(p, "順番が違った…");
			}
		});
		return InteractionResult.SUCCESS;
	}
}
