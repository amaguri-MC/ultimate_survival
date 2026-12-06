package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.KnifeData;
import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.Minigames;
import amaguri.ultimatesurvival.Stats;
import amaguri.ultimatesurvival.Telop;
import amaguri.ultimatesurvival.UsBlocks;
import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 火起こし系の操作の受付（操作表の fire 行）。条件はクライアント・サーバー両方で同じ判定にし、
 * 実処理はサーバーだけで行う。ミニゲームは開始時に材料を確認し、結果で再確認して消費する。
 */
public final class FireInteractions {
	private static final double MAX_DIST_SQ = 10.0 * 10.0;

	private FireInteractions() {}

	// ===== 入口 =====

	public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
		BlockPos pos = hit.getBlockPos();
		BlockState bs = level.getBlockState(pos);
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		boolean sneak = player.isShiftKeyDown();
		ServerPlayer sp = (!level.isClientSide() && player instanceof ServerPlayer s) ? s : null;
		ServerLevel sl = sp != null ? sp.level() : null;
		boolean busy = sp != null && Minigames.isPlaying(sp);

		// --- 組んだ焚き火 ---
		if (bs.is(UsBlocks.FIRE_PIT)) {
			FirePitBlock.Stage stage = bs.getValue(FirePitBlock.STAGE);
			if (stage == FirePitBlock.Stage.LAID && main.is(UsItems.FEATHER_STICK)) {
				if (sp != null) placeTinder(sp, sl, pos, bs);
				return InteractionResult.SUCCESS;
			}
			if (stage == FirePitBlock.Stage.TINDER) {
				if (KnifeData.isKnife(main) && off.is(Items.FLINT)) {
					if (sp != null && !busy) startStrike(sp, sl, pos, bs);
					return InteractionResult.SUCCESS;
				}
				if (main.is(UsItems.BOW_DRILL)) {
					if (sp != null && !busy) startDrill(sp, pos);
					return InteractionResult.SUCCESS;
				}
			}
			if (stage == FirePitBlock.Stage.EMBER && main.isEmpty()) {
				if (sp != null && !busy) startBlow(sp, sl, pos);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}

		// --- 点火中の焚き火 ---
		if (isLitCampfire(bs)) {
			if (main.is(UsItems.FIREWOOD)) {
				if (sp != null) addFuel(sp, sl, pos);
				return InteractionResult.SUCCESS;
			}
			if (main.is(Items.STICK) && count(player, UsItems.PLANT_FIBER) >= 1) {
				if (sp != null) makeTorch(sp, sl, pos);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}
		if (bs.is(Blocks.CAMPFIRE)) return InteractionResult.PASS;

		// --- 原木 ---
		if (bs.is(BlockTags.LOGS)) {
			if (sneak && main.is(ItemTags.AXES)) {
				if (sp != null && !busy) startSplit(sp, pos);
				return InteractionResult.SUCCESS;
			}
			if (sneak && KnifeData.isKnife(main) && off.isEmpty() && count(player, Items.STICK) >= 1) {
				if (sp != null && !busy) startBatonLog(sp, pos);
				return InteractionResult.SUCCESS;
			}
		}

		// --- 焚き付けを割る（ナイフ／薪・どこでも） ---
		if (canBatonKindling(player)) {
			if (sp != null && !busy) startBatonKindling(sp);
			return InteractionResult.SUCCESS;
		}

		// --- 薪組み（ブロック上面・原木以外） ---
		if (sneak && main.is(UsItems.FIREWOOD) && !bs.is(BlockTags.LOGS) && hit.getDirection() == Direction.UP) {
			if (sp != null && !busy) startFirelay(sp, sl, pos);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** 空中での右クリック。焚き付けのバトニングだけ（焚き火を狙っているときは除く）。 */
	public static InteractionResult onUseItem(Player player, Level level, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
		if (!canBatonKindling(player)) return InteractionResult.PASS;
		HitResult hr = player.pick(5.0, 1.0f, false);
		if (hr instanceof BlockHitResult bhr && hr.getType() == HitResult.Type.BLOCK) {
			BlockState s = level.getBlockState(bhr.getBlockPos());
			if (s.is(Blocks.CAMPFIRE) || s.is(UsBlocks.FIRE_PIT)) return InteractionResult.PASS;
		}
		if (!level.isClientSide() && player instanceof ServerPlayer sp && !Minigames.isPlaying(sp)) startBatonKindling(sp);
		return InteractionResult.SUCCESS;
	}

	private static boolean canBatonKindling(Player p) {
		return p.isShiftKeyDown() && KnifeData.isKnife(p.getMainHandItem())
			&& p.getOffhandItem().is(UsItems.FIREWOOD) && count(p, Items.STICK) >= 1;
	}

	private static boolean isLitCampfire(BlockState s) {
		return s.is(Blocks.CAMPFIRE) && s.getValue(CampfireBlock.LIT);
	}

	// ===== SPLIT：斧で原木→薪×4 =====

	private static void startSplit(ServerPlayer p, BlockPos pos) {
		Minigames.start(p, MinigameType.SPLIT, UsConfig.BASE_DIFFICULTY, 0, "薪", (pl, ok, score) -> {
			ServerLevel level = pl.level();
			ItemStack axe = pl.getMainHandItem();
			if (!axe.is(ItemTags.AXES) || !level.getBlockState(pos).is(BlockTags.LOGS) || tooFar(pl, pos)) {
				msg(pl, "斧か原木がなくなった…");
				return;
			}
			if (ok) {
				level.removeBlock(pos, false);
				give(pl, new ItemStack(UsItems.FIREWOOD, UsConfig.SPLIT_FIREWOOD_OUT));
				axe.hurtAndBreak(1, pl, InteractionHand.MAIN_HAND);
				sound(level, pos, SoundEvents.WOOD_BREAK, 1.0f, 0.9f);
				particles(level, pos, 12);
				msg(pl, "パカッ！薪が割れた");
			} else {
				sound(level, pos, SoundEvents.WOOD_HIT, 1.0f, 0.7f);
				msg(pl, "斧がはじかれた…原木は割れなかった");
			}
		});
	}

	// ===== BATON：原木→薪×2 =====

	private static void startBatonLog(ServerPlayer p, BlockPos pos) {
		float diff = FireLogic.knifeDifficulty(KnifeData.isDull(p.getMainHandItem()));
		Minigames.start(p, MinigameType.BATON, diff, UsConfig.BATON_HITS_LOG, "薪", (pl, ok, score) -> {
			ServerLevel level = pl.level();
			if (!KnifeData.isKnife(pl.getMainHandItem()) || !level.getBlockState(pos).is(BlockTags.LOGS)
				|| count(pl, Items.STICK) < 1 || tooFar(pl, pos)) {
				msg(pl, "ナイフか原木がなくなった…");
				return;
			}
			KnifeData.wear(pl, InteractionHand.MAIN_HAND, UsConfig.BATON_LOG_SHARP_LOSS, UsConfig.BATON_LOG_DUR_LOSS);
			if (ok) {
				level.removeBlock(pos, false);
				give(pl, new ItemStack(UsItems.FIREWOOD, UsConfig.BATON_LOG_FIREWOOD_OUT));
				sound(level, pos, SoundEvents.WOOD_BREAK, 1.0f, 1.1f);
				particles(level, pos, 10);
				msg(pl, "バキッ！原木が割れて薪になった");
			} else {
				sound(level, pos, SoundEvents.WOOD_HIT, 1.0f, 0.6f);
				msg(pl, "刃が抜けた…割れなかった");
			}
		});
	}

	// ===== BATON：薪→焚き付け×3 =====

	private static void startBatonKindling(ServerPlayer p) {
		float diff = FireLogic.knifeDifficulty(KnifeData.isDull(p.getMainHandItem()));
		Minigames.start(p, MinigameType.BATON, diff, UsConfig.BATON_HITS_FIREWOOD, "焚き付け", (pl, ok, score) -> {
			ItemStack wood = pl.getOffhandItem();
			if (!KnifeData.isKnife(pl.getMainHandItem()) || !wood.is(UsItems.FIREWOOD) || count(pl, Items.STICK) < 1) {
				msg(pl, "ナイフか薪がなくなった…");
				return;
			}
			KnifeData.wear(pl, InteractionHand.MAIN_HAND, UsConfig.KNIFE_USE_SHARP_LOSS, UsConfig.KNIFE_USE_DUR_LOSS);
			if (ok) {
				if (!pl.hasInfiniteMaterials()) wood.shrink(1);
				give(pl, new ItemStack(UsItems.KINDLING, UsConfig.BATON_KINDLING_OUT));
				sound(pl.level(), pl.blockPosition(), SoundEvents.WOOD_BREAK, 0.7f, 1.4f);
				msg(pl, "スパッ！薪が細く割れた（焚き付け）");
			} else {
				sound(pl.level(), pl.blockPosition(), SoundEvents.WOOD_HIT, 0.8f, 0.8f);
				msg(pl, "刃が抜けた…薪は無事だ");
			}
		});
	}

	// ===== FIRELAY：薪組み =====

	private static void startFirelay(ServerPlayer p, ServerLevel level, BlockPos below) {
		if (count(p, UsItems.FIREWOOD) < UsConfig.LAY_FIREWOOD || count(p, UsItems.KINDLING) < UsConfig.LAY_KINDLING) {
			msg(p, "薪" + UsConfig.LAY_FIREWOOD + "本と焚き付け" + UsConfig.LAY_KINDLING + "本が要る");
			return;
		}
		if (!canPlacePit(level, below)) {
			msg(p, "ここには組めない");
			return;
		}
		Minigames.start(p, MinigameType.FIRELAY, UsConfig.BASE_DIFFICULTY, 0, "組んだ焚き火", (pl, ok, score) -> {
			ServerLevel lv = pl.level();
			if (count(pl, UsItems.FIREWOOD) < UsConfig.LAY_FIREWOOD || count(pl, UsItems.KINDLING) < UsConfig.LAY_KINDLING
				|| !canPlacePit(lv, below) || tooFar(pl, below)) {
				msg(pl, "材料か場所がなくなった…");
				return;
			}
			if (ok) {
				take(pl, UsItems.FIREWOOD, UsConfig.LAY_FIREWOOD);
				take(pl, UsItems.KINDLING, UsConfig.LAY_KINDLING);
				boolean teepee = FireLogic.isTeepee(score);
				BlockState pit = UsBlocks.FIRE_PIT.defaultBlockState()
					.setValue(FirePitBlock.STAGE, FirePitBlock.Stage.LAID)
					.setValue(FirePitBlock.STYLE, teepee ? FirePitBlock.Style.TEEPEE : FirePitBlock.Style.CABIN);
				lv.setBlockAndUpdate(below.above(), pit);
				sound(lv, below.above(), SoundEvents.WOOD_BREAK, 0.8f, 1.2f);
				msg(pl, teepee ? "ティピー型に組めた！" : "井桁に組めた！");
			} else {
				sound(lv, below.above(), SoundEvents.WOOD_HIT, 0.8f, 0.6f);
				msg(pl, "ガラガラ…薪が崩れた");
			}
		});
	}

	private static boolean canPlacePit(Level level, BlockPos below) {
		BlockPos above = below.above();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
			&& level.getBlockState(above).canBeReplaced() && level.getFluidState(above).isEmpty();
	}

	// ===== tinder =====

	private static void placeTinder(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState bs) {
		if (!p.hasInfiniteMaterials()) p.getMainHandItem().shrink(1);
		level.setBlock(pos, bs.setValue(FirePitBlock.STAGE, FirePitBlock.Stage.TINDER), 3);
		sound(level, pos, SoundEvents.GRASS_BREAK, 0.8f, 1.2f);
		msg(p, "火口をそっと置いた");
	}

	// ===== STRIKE =====

	private static void startStrike(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState bs) {
		boolean rain = rainExposed(level, pos);
		boolean teepee = bs.getValue(FirePitBlock.STYLE) == FirePitBlock.Style.TEEPEE;
		int extra = FireLogic.catchPercent(rain, teepee);
		float diff = FireLogic.strikeDifficulty(KnifeData.isDull(p.getMainHandItem()), rain);
		Minigames.start(p, MinigameType.STRIKE, diff, extra, "火種", (pl, ok, score) -> {
			ServerLevel lv = pl.level();
			BlockState cur = lv.getBlockState(pos);
			ItemStack flint = pl.getOffhandItem();
			if (!cur.is(UsBlocks.FIRE_PIT) || cur.getValue(FirePitBlock.STAGE) != FirePitBlock.Stage.TINDER
				|| !KnifeData.isKnife(pl.getMainHandItem()) || !flint.is(Items.FLINT) || tooFar(pl, pos)) {
				msg(pl, "道具か火口がなくなった…");
				return;
			}
			KnifeData.wear(pl, InteractionHand.MAIN_HAND, UsConfig.KNIFE_USE_SHARP_LOSS, UsConfig.KNIFE_USE_DUR_LOSS);
			boolean broke = !pl.hasInfiniteMaterials() && lv.getRandom().nextFloat() < UsConfig.FLINT_BREAK_CHANCE;
			if (broke) flint.shrink(1);
			sound(lv, pos, SoundEvents.FLINTANDSTEEL_USE, 1.0f, 1.3f);
			if (ok) {
				FirePitBlock.setEmber(lv, pos, cur);
				particles(lv, pos, 8);
				msg(pl, "チッ…火種ができた！すぐ吹こう" + (broke ? "（火打ち石が欠けた）" : ""));
			} else {
				msg(pl, "火花は火口に移らなかった…" + (broke ? "（火打ち石が欠けた）" : ""));
			}
		});
	}

	// ===== DRILL =====

	private static void startDrill(ServerPlayer p, BlockPos pos) {
		Minigames.start(p, MinigameType.DRILL, UsConfig.BASE_DIFFICULTY, 0, "火種", (pl, ok, score) -> {
			ServerLevel lv = pl.level();
			BlockState cur = lv.getBlockState(pos);
			ItemStack drill = pl.getMainHandItem();
			if (!cur.is(UsBlocks.FIRE_PIT) || cur.getValue(FirePitBlock.STAGE) != FirePitBlock.Stage.TINDER
				|| !drill.is(UsItems.BOW_DRILL) || tooFar(pl, pos)) {
				msg(pl, "道具か火口がなくなった…");
				return;
			}
			drill.hurtAndBreak(1, pl, InteractionHand.MAIN_HAND);
			if (ok) {
				FirePitBlock.setEmber(lv, pos, cur);
				sound(lv, pos, SoundEvents.FIRECHARGE_USE, 0.6f, 1.4f);
				particles(lv, pos, 8);
				msg(pl, "煙が立った…火種ができた！すぐ吹こう");
			} else {
				msg(pl, "熱が足りなかった…火種はできなかった");
			}
		});
	}

	// ===== BLOW =====

	private static void startBlow(ServerPlayer p, ServerLevel level, BlockPos pos) {
		FireData bd = FireData.get(level);
		long now = level.getGameTime();
		if (bd.isBlowing(pos, now)) {
			msg(p, "だれかが吹いている最中だ");
			return;
		}
		// 吹いている間は火種の期限を止める（ミニゲームのタイムアウトより長く延ばす）
		long until = now + UsConfig.MINIGAME_TIMEOUT_TICKS + 200;
		bd.setBlowing(pos, until);
		bd.setEmberExpiry(pos, until);
		level.scheduleTick(pos, UsBlocks.FIRE_PIT, (int) (until - now));
		Minigames.start(p, MinigameType.BLOW, UsConfig.BASE_DIFFICULTY, 0, "焚き火", (pl, ok, score) -> {
			ServerLevel lv = pl.level();
			BlockState cur = lv.getBlockState(pos);
			FireData.get(lv).clearBlowing(pos);
			if (!cur.is(UsBlocks.FIRE_PIT) || cur.getValue(FirePitBlock.STAGE) != FirePitBlock.Stage.EMBER) {
				msg(pl, "火種はもう消えてしまった…");
				return;
			}
			FireData data = FireData.get(lv);
			data.removeEmber(pos);
			if (ok) {
				boolean teepee = cur.getValue(FirePitBlock.STYLE) == FirePitBlock.Style.TEEPEE;
				BlockState camp = Blocks.CAMPFIRE.defaultBlockState()
					.setValue(CampfireBlock.LIT, true)
					.setValue(CampfireBlock.FACING, pl.getDirection().getOpposite());
				lv.setBlockAndUpdate(pos, camp);
				data.setFuel(pos, FireLogic.startFuel(teepee));
				Stats.add(pl, Stats.FIRES_LIT, 1);
				sound(lv, pos, SoundEvents.FLINTANDSTEEL_USE, 1.0f, 0.8f);
				particles(lv, pos, 14);
				Telop.send(pl, "火がついた！", "約" + FireLogic.minutesLeft(FireLogic.startFuel(teepee)) + "分もつ", Telop.ORANGE, 50);
			} else {
				lv.setBlock(pos, cur.setValue(FirePitBlock.STAGE, FirePitBlock.Stage.LAID), 3);
				sound(lv, pos, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.5f);
				msg(pl, "火種が消えた…もう一度フェザースティックから");
			}
		});
	}

	// ===== 燃料追加・松明 =====

	private static void addFuel(ServerPlayer p, ServerLevel level, BlockPos pos) {
		FireData data = FireData.get(level);
		int cur = data.getFuel(pos);
		if (cur < 0) cur = 0;
		if (FireLogic.isFuelFull(cur)) {
			msg(p, "もう薪はくべられない（満タン）");
			return;
		}
		int next = FireLogic.addFuel(cur);
		if (!p.hasInfiniteMaterials()) p.getMainHandItem().shrink(1);
		data.setFuel(pos, next);
		sound(level, pos, SoundEvents.WOOD_HIT, 0.8f, 1.0f);
		msg(p, "薪をくべた（あと約" + FireLogic.minutesLeft(next) + "分）");
	}

	private static void makeTorch(ServerPlayer p, ServerLevel level, BlockPos pos) {
		if (!p.hasInfiniteMaterials()) {
			p.getMainHandItem().shrink(1);
			take(p, UsItems.PLANT_FIBER, 1);
		}
		give(p, new ItemStack(Items.TORCH));
		sound(level, pos, SoundEvents.FLINTANDSTEEL_USE, 0.6f, 1.6f);
		msg(p, "棒に火を移して松明にした");
	}

	// ===== 共通部品 =====

	/** 雨が降っていて空が見える。 */
	public static boolean rainExposed(Level level, BlockPos pos) {
		return level.isRaining() && level.canSeeSky(pos.above());
	}

	private static boolean tooFar(ServerPlayer p, BlockPos pos) {
		return p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > MAX_DIST_SQ;
	}

	public static int count(Player p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.is(item)) n += s.getCount();
		}
		return n;
	}

	public static void take(Player p, Item item, int n) {
		if (p.hasInfiniteMaterials()) return;
		for (int i = 0; i < p.getInventory().getContainerSize() && n > 0; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.is(item)) continue;
			int t = Math.min(n, s.getCount());
			s.shrink(t);
			n -= t;
		}
	}

	private static void give(ServerPlayer p, ItemStack stack) {
		p.getInventory().placeItemBackInInventory(stack);
	}

	private static void msg(ServerPlayer p, String text) {
		p.sendOverlayMessage(Component.literal(text));
	}

	private static void sound(Level level, BlockPos pos, SoundEvent ev, float vol, float pitch) {
		level.playSound(null, pos, ev, SoundSource.BLOCKS, vol, pitch);
	}

	private static void particles(ServerLevel level, BlockPos pos, int n) {
		level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, n, 0.2, 0.1, 0.2, 0.02);
	}
}
