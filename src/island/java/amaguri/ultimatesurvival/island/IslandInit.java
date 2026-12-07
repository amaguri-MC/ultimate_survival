package amaguri.ultimatesurvival.island;

import amaguri.ultimatesurvival.Island;
import amaguri.ultimatesurvival.UltimateSurvival;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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

	private static IslandBuilder builder;
	private static boolean checked;
	private static int ticks;

	private IslandInit() {}

	public static void init() {
		Island.spawnProvider = server -> {
			IslandState st = IslandState.get(server);
			return st.built() ? st.spawn() : null;
		};
		ServerLifecycleEvents.SERVER_STARTED.register(server -> reset());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
		ServerTickEvents.END_SERVER_TICK.register(IslandInit::tick);
	}

	private static void reset() {
		builder = null;
		checked = false;
		ticks = 0;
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
		boolean done;
		try {
			done = builder.tick(BUILD_BUDGET_NANOS);
		} catch (RuntimeException e) {
			UltimateSurvival.LOGGER.error("島の建設に失敗しました", e);
			platform(ow, false);
			builder = null;
			return;
		}
		ticks++;
		if (done) {
			finish(server, ow);
			return;
		}
		boolean bar = ticks % BAR_INTERVAL == 0;
		Component msg = Component.literal("島を作っています… " + builder.percent() + "%");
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
