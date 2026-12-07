package amaguri.ultimatesurvival.challenge;

import amaguri.ultimatesurvival.Body;
import amaguri.ultimatesurvival.BodyState;
import amaguri.ultimatesurvival.KnifeData;
import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.Minigames;
import amaguri.ultimatesurvival.Stats;
import amaguri.ultimatesurvival.Telop;
import amaguri.ultimatesurvival.UsBlocks;
import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import amaguri.ultimatesurvival.net.ChallengeSyncPayload;
import amaguri.ultimatesurvival.net.ResultPayload;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.clock.WorldClock;

/** 担当: challenge。1週間チャレンジ・/us コマンド・寝床の設置。入口（シグネチャは変えない）。 */
public final class ChallengeInit {
	private static final int SYNC_INTERVAL = 20;
	private static final int TELOP_TICKS = 100;

	private ChallengeInit() {}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(buildCommand()));

		ServerTickEvents.END_SERVER_TICK.register(ChallengeInit::onTick);

		// 挑戦中の死亡は脱落
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) onPlayerDeath(p);
		});
		// リスポーンしたら脱落者をスペクテイターに
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> onRespawnOrJoin(newPlayer, true));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			onRespawnOrJoin(p, false);
			sync(server, p);
		});

		UseBlockCallback.EVENT.register(ChallengeInit::onUseBlock);
	}

	// ===== 時計 =====

	private static Holder<WorldClock> clock(MinecraftServer server) {
		return server.overworld().dimensionType().defaultClock().orElseThrow();
	}

	private static long now(MinecraftServer server) {
		return server.clockManager().getTotalTicks(clock(server));
	}

	private static void setNow(MinecraftServer server, long ticks) {
		server.clockManager().setTotalTicks(clock(server), ticks);
	}

	// ===== コマンド =====

	private static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("us")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
		root.then(Commands.literal("start").executes(ctx -> {
			start(ctx.getSource().getServer());
			return 1;
		}));
		root.then(Commands.literal("stop").executes(ctx -> {
			stop(ctx.getSource().getServer());
			ctx.getSource().sendSuccess(() -> Component.literal("チャレンジを止めた"), true);
			return 1;
		}));
		root.then(Commands.literal("status").executes(ctx -> {
			status(ctx);
			return 1;
		}));

		LiteralArgumentBuilder<CommandSourceStack> debug = Commands.literal("debug");
		debug.then(Commands.literal("thirst").then(Commands.argument("value", FloatArgumentType.floatArg(0f, UsConfig.THIRST_MAX)).executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			float v = FloatArgumentType.getFloat(ctx, "value");
			Body.get(p).thirst = v;
			ctx.getSource().sendSuccess(() -> Component.literal("渇きを " + v + " にした"), false);
			return 1;
		})));
		debug.then(Commands.literal("temp").then(Commands.argument("value", FloatArgumentType.floatArg(-UsConfig.TEMP_MAX, UsConfig.TEMP_MAX)).executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			float v = FloatArgumentType.getFloat(ctx, "value");
			Body.get(p).temp = v;
			ctx.getSource().sendSuccess(() -> Component.literal("体温を " + v + " にした"), false);
			return 1;
		})));
		debug.then(Commands.literal("stomach").then(Commands.argument("seconds", IntegerArgumentType.integer(0, UsConfig.STOMACH_MAX / 20)).executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			int s = IntegerArgumentType.getInteger(ctx, "seconds");
			Body.get(p).stomachTicks = s * 20;
			ctx.getSource().sendSuccess(() -> Component.literal("腹痛を " + s + " 秒にした"), false);
			return 1;
		})));
		debug.then(Commands.literal("day").then(Commands.argument("n", IntegerArgumentType.integer(1, UsConfig.CHALLENGE_DAYS + 1)).executes(ctx -> {
			MinecraftServer server = ctx.getSource().getServer();
			ChallengeState st = ChallengeState.get(server);
			if (!st.running()) {
				ctx.getSource().sendFailure(Component.literal("チャレンジ中ではない（/us start が先）"));
				return 0;
			}
			int n = IntegerArgumentType.getInteger(ctx, "n");
			setNow(server, ChallengeLogic.timeForDay(st.start(), n));
			ctx.getSource().sendSuccess(() -> Component.literal(n + "日目の朝にした"), true);
			return 1;
		})));
		LiteralArgumentBuilder<CommandSourceStack> game = Commands.literal("game");
		for (MinigameType type : MinigameType.values()) {
			game.then(Commands.literal(type.name().toLowerCase()).executes(ctx -> {
				ServerPlayer p = ctx.getSource().getPlayerOrException();
				int extra = switch (type) {
					case STRIKE -> UsConfig.STRIKE_CATCH_PERCENT;
					case BATON -> UsConfig.BATON_HITS_FIREWOOD;
					default -> 0;
				};
				Minigames.start(p, type, UsConfig.BASE_DIFFICULTY, extra, "テスト：" + type.jaName, (player, success, score) ->
					player.sendSystemMessage(Component.literal("[ミニゲーム] " + type.jaName + "：" + (success ? "成功" : "失敗") + "（score=" + score + "）")));
				return 1;
			}));
		}
		debug.then(game);
		debug.then(Commands.literal("kit").executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			for (Item item : UsItems.ALL) give(p, new ItemStack(item));
			ctx.getSource().sendSuccess(() -> Component.literal("全アイテムを1個ずつ配った"), false);
			return 1;
		}));
		root.then(debug);
		return root;
	}

	private static void status(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		ChallengeState st = ChallengeState.get(server);
		String text;
		if (!st.running()) {
			text = "チャレンジは動いていない";
		} else {
			int day = ChallengeLogic.dayOf(now(server), st.start());
			int running = 0, out = 0, clear = 0;
			for (int s : st.statuses().values()) {
				if (s == ChallengeLogic.STATUS_RUNNING) running++;
				else if (s == ChallengeLogic.STATUS_ELIMINATED) out++;
				else if (s == ChallengeLogic.STATUS_CLEARED) clear++;
			}
			text = "チャレンジ中 DAY " + Math.min(day, UsConfig.CHALLENGE_DAYS) + " / " + UsConfig.CHALLENGE_DAYS
				+ "　挑戦中 " + running + "人・脱落 " + out + "人・クリア " + clear + "人";
		}
		ctx.getSource().sendSuccess(() -> Component.literal(text), false);
	}

	// ===== 開始・終了 =====

	private static void start(MinecraftServer server) {
		ChallengeState st = ChallengeState.get(server);
		long startTime = ChallengeLogic.startTimeFor(now(server));
		setNow(server, startTime);
		server.setWeatherParameters(UsConfig.DAY_TICKS, 0, false, false);
		st.begin(startTime);
		net.minecraft.core.BlockPos islandSpawn = amaguri.ultimatesurvival.Island.spawn(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.setGameMode(GameType.SURVIVAL);
			if (islandSpawn != null) {
				p.teleportTo(server.overworld(), islandSpawn.getX() + 0.5, islandSpawn.getY(), islandSpawn.getZ() + 0.5,
					java.util.Set.of(), p.getYRot(), p.getXRot(), true);
			}
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			p.getFoodData().setSaturation(5f);
			BodyState body = Body.get(p);
			body.reset();
			Stats.reset(p);
			p.getInventory().clearContent();
			ItemStack knife = new ItemStack(UsItems.STEEL_KNIFE);
			KnifeData.setSharp(knife, UsConfig.KNIFE_SHARP_MAX);
			give(p, knife);
			st.set(p.getUUID(), ChallengeLogic.STATUS_RUNNING, 1);
			Telop.send(p, "1週間サバイバル開始！", "DAY 1 / " + UsConfig.CHALLENGE_DAYS, Telop.YELLOW, TELOP_TICKS);
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(server, p);
	}

	private static void stop(MinecraftServer server) {
		ChallengeState st = ChallengeState.get(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (st.statusOf(p.getUUID()) == ChallengeLogic.STATUS_ELIMINATED) p.setGameMode(GameType.SURVIVAL);
		}
		st.clearAll();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(server, p);
	}

	private static void give(ServerPlayer p, ItemStack stack) {
		if (!p.getInventory().add(stack)) p.drop(stack, false);
	}

	// ===== 毎tick =====

	private static void onTick(MinecraftServer server) {
		if (server.getTickCount() % SYNC_INTERVAL != 0) return;
		ChallengeState st = ChallengeState.get(server);
		if (st.running()) {
			long now = now(server);
			int day = ChallengeLogic.dayOf(now, st.start());
			if (day != st.lastDay()) {
				st.setLastDay(day);
				if (ChallengeLogic.isCleared(now, st.start(), UsConfig.CHALLENGE_DAYS)) {
					clearSurvivors(server, st);
				} else {
					announceDay(server, st, day);
				}
			}
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(server, p);
	}

	private static void announceDay(MinecraftServer server, ChallengeState st, int day) {
		String main = ChallengeLogic.dayTelop(day, UsConfig.CHALLENGE_DAYS);
		if (main == null) return;
		String sub = "DAY " + day + " / " + UsConfig.CHALLENGE_DAYS;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (st.statusOf(p.getUUID()) != ChallengeLogic.STATUS_RUNNING) continue;
			st.set(p.getUUID(), ChallengeLogic.STATUS_RUNNING, day);
			Telop.send(p, main, sub, day == UsConfig.CHALLENGE_DAYS ? Telop.RED : Telop.YELLOW, TELOP_TICKS);
		}
	}

	/** 8日目の朝：生きている挑戦者をクリアにする。 */
	private static void clearSurvivors(MinecraftServer server, ChallengeState st) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) clearPlayer(p, st);
		finishIfAllDone(server, st);
	}

	private static void clearPlayer(ServerPlayer p, ChallengeState st) {
		if (st.statusOf(p.getUUID()) != ChallengeLogic.STATUS_RUNNING || !p.isAlive()) return;
		st.set(p.getUUID(), ChallengeLogic.STATUS_CLEARED, UsConfig.CHALLENGE_DAYS);
		Telop.send(p, "1週間 生き延びた！！", "おめでとう！", Telop.GREEN, TELOP_TICKS * 2);
		sendResult(p, true, UsConfig.CHALLENGE_DAYS);
	}

	private static void finishIfAllDone(MinecraftServer server, ChallengeState st) {
		if (st.running() && ChallengeLogic.allDone(st.statuses().values())) st.end();
	}

	private static void sendResult(ServerPlayer p, boolean cleared, int day) {
		ServerPlayNetworking.send(p, new ResultPayload(cleared, day, ChallengeLogic.resultLabels(),
			ChallengeLogic.resultValues(day, UsConfig.CHALLENGE_DAYS, Stats.all(p))));
	}

	private static void sync(MinecraftServer server, ServerPlayer p) {
		ChallengeState st = ChallengeState.get(server);
		long now = now(server);
		int day = st.running() ? Math.min(ChallengeLogic.dayOf(now, st.start()), UsConfig.CHALLENGE_DAYS) : 0;
		int status = st.statusOf(p.getUUID());
		if (status == ChallengeLogic.STATUS_ELIMINATED || status == ChallengeLogic.STATUS_CLEARED) day = Math.min(st.dayOf(p.getUUID()), UsConfig.CHALLENGE_DAYS);
		ServerPlayNetworking.send(p, new ChallengeSyncPayload(st.running(), day, UsConfig.CHALLENGE_DAYS, status, ChallengeLogic.dayFraction(now)));
	}

	// ===== 死亡・リスポーン =====

	private static void onPlayerDeath(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		if (server == null) return;
		ChallengeState st = ChallengeState.get(server);
		if (!st.running() || st.statusOf(p.getUUID()) != ChallengeLogic.STATUS_RUNNING) return;
		int day = Math.min(ChallengeLogic.dayOf(now(server), st.start()), UsConfig.CHALLENGE_DAYS);
		st.set(p.getUUID(), ChallengeLogic.STATUS_ELIMINATED, day);
		finishIfAllDone(server, st);
		sync(server, p);
	}

	/** 脱落者はスペクテイターにし、大テロップと記録画面を1回だけ送る。参加時は取り残しのクリア判定もする。 */
	private static void onRespawnOrJoin(ServerPlayer p, boolean respawned) {
		MinecraftServer server = p.level().getServer();
		if (server == null) return;
		ChallengeState st = ChallengeState.get(server);
		int status = st.statusOf(p.getUUID());
		if (status == ChallengeLogic.STATUS_RUNNING && !respawned && st.running()
			&& ChallengeLogic.isCleared(now(server), st.start(), UsConfig.CHALLENGE_DAYS)) {
			clearPlayer(p, st);
			finishIfAllDone(server, st);
			return;
		}
		if (status != ChallengeLogic.STATUS_ELIMINATED) return;
		p.setGameMode(GameType.SPECTATOR);
		if (!st.isNotified(p.getUUID())) {
			st.markNotified(p.getUUID());
			int day = st.dayOf(p.getUUID());
			Telop.send(p, "脱落…", "DAY " + day + " で力尽きた", Telop.RED, TELOP_TICKS * 2);
			sendResult(p, false, day);
		}
		sync(server, p);
	}

	// ===== 寝床の設置（植物繊維8＋棒4・スニークで上面 → 縛る） =====

	private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()) return InteractionResult.PASS;
		if (player.getMainHandItem().getItem() != UsItems.PLANT_FIBER) return InteractionResult.PASS;
		if (hit.getDirection() != Direction.UP) return InteractionResult.PASS;
		if (count(player, UsItems.PLANT_FIBER) < UsConfig.BED_FIBERS || count(player, Items.STICK) < UsConfig.BED_STICKS) return InteractionResult.PASS;
		BlockPos target = hit.getBlockPos().above();
		if (!canPlaceBed(level, target)) return InteractionResult.PASS;
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

		Minigames.start(sp, MinigameType.LASH, UsConfig.BASE_DIFFICULTY, 0, "寝床", (p, success, score) -> {
			if (!success) {
				p.sendOverlayMessage(Component.literal("縛りに失敗した…"));
				return;
			}
			Level lv = p.level();
			if (count(p, UsItems.PLANT_FIBER) < UsConfig.BED_FIBERS || count(p, Items.STICK) < UsConfig.BED_STICKS) {
				p.sendOverlayMessage(Component.literal("材料が足りなくなった"));
				return;
			}
			if (!canPlaceBed(lv, target)) {
				p.sendOverlayMessage(Component.literal("ここには置けなくなった"));
				return;
			}
			consume(p, UsItems.PLANT_FIBER, UsConfig.BED_FIBERS);
			consume(p, Items.STICK, UsConfig.BED_STICKS);
			lv.setBlock(target, UsBlocks.LEAF_BED.defaultBlockState(), 3);
			lv.playSound(null, target, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
			p.sendOverlayMessage(Component.literal("寝床ができた！ 夜に右クリックで眠れる"));
		});
		return InteractionResult.SUCCESS;
	}

	private static boolean canPlaceBed(Level level, BlockPos pos) {
		BlockState here = level.getBlockState(pos);
		if (!here.canBeReplaced() || !level.getFluidState(pos).isEmpty()) return false;
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	static int count(Player player, Item item) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.getItem() == item) n += s.getCount();
		}
		return n;
	}

	static void consume(Player player, Item item, int amount) {
		int left = amount;
		for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.getItem() != item) continue;
			int take = Math.min(left, s.getCount());
			s.shrink(take);
			left -= take;
		}
	}
}
