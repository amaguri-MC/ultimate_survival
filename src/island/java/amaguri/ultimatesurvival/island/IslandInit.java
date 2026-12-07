package amaguri.ultimatesurvival.island;

import amaguri.ultimatesurvival.Island;
import amaguri.ultimatesurvival.UltimateSurvival;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/** 担当: island。入口（シグネチャは変えない）。 */
public final class IslandInit {
	/** ワールドタイプ「無人島」の overworld が使う noise_settings */
	public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, UltimateSurvival.id("island"));

	/** 1tick に建設へ使う時間（ナノ秒）。20tick/秒 の 50ms のうち半分まで */
	private static final long BUILD_BUDGET_NANOS = 25_000_000L;
	/** 建設中にプレイヤーを待たせる見えない足場の高さ（島の上空） */
	private static final int HOVER_Y = 118;
	private static final int HOVER_R = 2;
	/** アクションバーを出す間隔（tick） */
	private static final int BAR_INTERVAL = 5;
	/** 建設が例外で止まったとき、続きから再試行するまでの待ち（tick） */
	private static final int RETRY_DELAY = 100;
	/** この回数失敗したら諦める */
	private static final int MAX_FAILURES = 3;

	private static IslandBuilder builder;
	private static boolean checked;
	private static int ticks;
	private static int failures;
	/** 次に再試行する tick（0 = 待っていない） */
	private static int retryAt;

	private IslandInit() {}

	public static void init() {
		Island.spawnProvider = server -> {
			IslandState st = IslandState.get(server);
			return st.built() ? st.spawn() : null;
		};
		ServerLifecycleEvents.SERVER_STARTED.register(server -> reset());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
		ServerTickEvents.END_SERVER_TICK.register(IslandInit::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(server, handler.getPlayer()));
	}

	/** 入ってきた人: 建設中なら足場で待たせる。足場の上で待っていた人が建設後に戻ってきたらスポーン（安全な場所）へ。 */
	private static void onJoin(MinecraftServer server, ServerPlayer p) {
		ServerLevel ow = server.overworld();
		if (builder != null) {
			hover(ow, p);
			return;
		}
		if (p.level() == ow && onPlatformSpot(p) && isIslandWorld(ow)) {
			land(server, ow, p);
		}
	}

	/** 足場（今は無いかもしれない）の上空あたりにいるか。 */
	static boolean onPlatformSpot(ServerPlayer p) {
		return isNearPlatform(p.getX(), p.getY(), p.getZ());
	}

	/** 純粋関数: 足場のまわり（横は足場の幅+1、高さは足場の少し下から上）にいるか。 */
	public static boolean isNearPlatform(double x, double y, double z) {
		return Math.abs(x - 0.5) <= HOVER_R + 1.5 && Math.abs(z - 0.5) <= HOVER_R + 1.5 && y >= HOVER_Y - 2 && y <= HOVER_Y + 8;
	}

	/** 安全に降ろす。島ができていればスポーン、できていなければスポーン予定地の一番上（海面など）。 */
	private static void land(MinecraftServer server, ServerLevel ow, ServerPlayer p) {
		IslandState st = IslandState.get(server);
		double x, y, z;
		if (st.built()) {
			BlockPos s = st.spawn();
			x = s.getX() + 0.5;
			y = s.getY();
			z = s.getZ() + 0.5;
		} else {
			int sx = 0, sz = 0;
			try {
				IslandData d = IslandData.get();
				sx = d.spawnX;
				sz = d.spawnZ;
			} catch (RuntimeException ignored) {}
			ow.getChunk(sx >> 4, sz >> 4);
			x = sx + 0.5;
			y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING, sx, sz);
			z = sz + 0.5;
		}
		p.teleportTo(ow, x, y, z, Set.<Relative>of(), 180.0f, 0.0f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	private static void reset() {
		builder = null;
		checked = false;
		ticks = 0;
		failures = 0;
		retryAt = 0;
	}

	/** overworld がワールドタイプ「無人島」で作られているか。 */
	public static boolean isIslandWorld(ServerLevel level) {
		return level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g && g.generatorSettings().is(SETTINGS);
	}

	private static void tick(MinecraftServer server) {
		if (!checked) {
			checked = true;
			ServerLevel ow = server.overworld();
			if (isIslandWorld(ow) && !IslandState.get(server).built()) {
				try {
					builder = new IslandBuilder(ow, IslandData.get());
					platform(ow, true);
					UltimateSurvival.LOGGER.info("無人島を建て始めます");
				} catch (RuntimeException e) {
					UltimateSurvival.LOGGER.error("島データを読めませんでした", e);
					builder = null;
				}
			}
		}
		if (builder == null) return;
		ServerLevel ow = server.overworld();
		ticks++;
		boolean waiting = retryAt != 0 && ticks < retryAt;
		if (!waiting) {
			retryAt = 0;
			boolean done;
			try {
				done = builder.tick(BUILD_BUDGET_NANOS);
			} catch (RuntimeException e) {
				failures++;
				UltimateSurvival.LOGGER.error("島の建設で例外（{}回目）", failures, e);
				if (failures >= MAX_FAILURES) {
					giveUp(server, ow);
					return;
				}
				retryAt = ticks + RETRY_DELAY; // 少し待って続きから（同じ列からやり直す）
				done = false;
			}
			if (done) {
				finish(server, ow);
				return;
			}
		}
		boolean bar = ticks % BAR_INTERVAL == 0;
		Component msg = retryAt != 0
			? Component.literal("島づくりで問題が起きました。もう一度試します…（" + failures + "/" + MAX_FAILURES + "）")
			: Component.literal("島を作っています… " + builder.percent() + "%");
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			hover(ow, p);
			if (bar) p.sendSystemMessage(msg, true);
		}
	}

	/** 建設中は島の上空の見えない足場の上で待つ。 */
	private static void hover(ServerLevel ow, ServerPlayer p) {
		double x = p.getX(), y = p.getY(), z = p.getZ();
		boolean away = p.level() != ow || Math.abs(x - 0.5) > HOVER_R + 0.5 || Math.abs(z - 0.5) > HOVER_R + 0.5
			|| y < HOVER_Y + 0.5 || y > HOVER_Y + 6;
		if (away) {
			p.teleportTo(ow, 0.5, HOVER_Y + 1, 0.5, Set.<Relative>of(), p.getYRot(), p.getXRot(), true);
			p.setDeltaMovement(Vec3.ZERO);
		}
		p.resetFallDistance();
	}

	private static void platform(ServerLevel ow, boolean place) {
		ow.getChunk(0, 0);
		ow.getChunk(-1, -1);
		ow.getChunk(-1, 0);
		ow.getChunk(0, -1);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -HOVER_R; x <= HOVER_R; x++) {
			for (int z = -HOVER_R; z <= HOVER_R; z++) {
				pos.set(x, HOVER_Y, z);
				if (place) {
					ow.setBlock(pos, Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
				} else if (ow.getBlockState(pos).is(Blocks.BARRIER)) {
					ow.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
	}

	/** 何度も失敗したら諦める。足場を消して、待っていた人を安全な高さへ降ろして知らせる。 */
	private static void giveUp(MinecraftServer server, ServerLevel ow) {
		builder = null;
		retryAt = 0;
		Component msg = Component.literal("島を作れませんでした（ログを見てください）。再起動するともう一度作ります");
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.level() == ow && onPlatformSpot(p)) land(server, ow, p);
			p.sendSystemMessage(msg, true);
		}
		platform(ow, false);
		UltimateSurvival.LOGGER.error("無人島の建設を諦めました（{}回失敗）", failures);
	}

	private static void finish(MinecraftServer server, ServerLevel ow) {
		IslandData data = IslandData.get();
		builder = null;
		platform(ow, false);
		BlockPos spawn = new BlockPos(data.spawnX, data.spawnY, data.spawnZ);
		IslandState st = IslandState.get(server);
		if (!st.built()) {
			for (IslandData.Animal a : data.animals) {
				Identifier id = Identifier.tryParse(a.id());
				if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) continue;
				EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(id);
				ow.getChunk(a.x() >> 4, a.z() >> 4);
				type.spawn(ow, new BlockPos(a.x(), a.y(), a.z()), EntitySpawnReason.EVENT);
			}
			st.markBuilt(spawn);
		}
		server.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, spawn, 180.0f, 0.0f));
		Component msg = Component.literal("島ができました！ 南の砂浜からスタート");
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.teleportTo(ow, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.<Relative>of(), 180.0f, 0.0f, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			p.sendSystemMessage(msg, true);
		}
		UltimateSurvival.LOGGER.info("無人島ができました（{} tick）", ticks);
	}
}
