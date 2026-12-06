package amaguri.ultimatesurvival.body;

import amaguri.ultimatesurvival.Body;
import amaguri.ultimatesurvival.BodyState;
import amaguri.ultimatesurvival.Stats;
import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import amaguri.ultimatesurvival.net.BodySyncPayload;
import amaguri.ultimatesurvival.net.DrinkPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 担当: body。渇き・体温・腹痛・飲み水（入口。シグネチャは変えない）。 */
public final class BodyInit {
	private BodyInit() {}

	// 自分用の定数（UsConfig に無い値）
	private static final int SIP_COOLDOWN_TICKS = 8;
	private static final int SYNC_INTERVAL = 10;
	private static final int EFFECT_TICKS = 60;
	private static final int HEATSTROKE_NAUSEA_TICKS = 100;
	private static final float STOMACH_EXHAUST_PER_TICK = 0.004f;
	private static final float STOMACH_EXHAUST_SPRINT_PER_TICK = 0.05f;
	private static final long NIGHT_START = 13000L, NIGHT_END = 23000L;

	private record PendingEat(Item item, InteractionHand hand, int count) {}

	private static final Map<UUID, Integer> LAST_SIP = new HashMap<>();
	private static final Map<UUID, PendingEat> PENDING_EAT = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(BodyInit::tickServer);

		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			// Body は copyOnDeath しない＝新しいプレイヤーは初期値だが、念のため明示的に戻す
			if (!alive) Body.get(newPlayer).reset();
			forget(newPlayer.getUUID());
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer sp) {
				Body.get(sp).reset();
				forget(sp.getUUID());
			}
		});
		ServerPlayerEvents.LEAVE.register(sp -> forget(sp.getUUID()));

		ServerPlayNetworking.registerGlobalReceiver(DrinkPayload.TYPE,
			(payload, context) -> context.server().execute(() -> handSip(context.player())));

		UseItemCallback.EVENT.register((player, level, hand) -> tryFilter(player, level, hand));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> tryFilter(player, level, hand));
	}

	private static void forget(UUID id) {
		LAST_SIP.remove(id);
		PENDING_EAT.remove(id);
	}

	// ===================== 公開ヘルパー =====================

	public static boolean isBodyActive(ServerPlayer p) {
		GameType gt = p.gameMode();
		return p.isAlive() && (gt == GameType.SURVIVAL || gt == GameType.ADVENTURE);
	}

	/** 確率 chance で腹痛にする。かかったら true。 */
	public static boolean infect(ServerPlayer p, float chance) {
		if (chance <= 0f) return false;
		if (p.level().getRandom().nextFloat() >= chance) return false;
		BodyState b = Body.get(p);
		boolean fresh = b.stomachTicks <= 0;
		b.stomachTicks = BodyLogic.stomachAfterInfect(b.stomachTicks);
		if (fresh) {
			b.timerC = 0;
			Stats.add(p, Stats.STOMACH, 1);
			actionBar(p, "お腹が痛い…");
		}
		return true;
	}

	/** 渇きを回復（上限100）し、飲んだ回数を加算。 */
	public static void drink(ServerPlayer p, float amount) {
		BodyState b = Body.get(p);
		b.thirst = Math.min(UsConfig.THIRST_MAX, b.thirst + amount);
		b.timerA = 0;
		Stats.add(p, Stats.WATER_DRUNK, 1);
	}

	private static void actionBar(ServerPlayer p, String text) {
		p.sendSystemMessage(Component.literal(text), true);
	}

	// ===================== 水をすする =====================

	private static void handSip(ServerPlayer p) {
		if (!isBodyActive(p)) return;
		if (!p.getMainHandItem().isEmpty() || !p.isShiftKeyDown()) return;
		int now = p.level().getServer().getTickCount();
		Integer last = LAST_SIP.get(p.getUUID());
		if (last != null && now - last < SIP_COOLDOWN_TICKS && now >= last) return;
		if (!lookingAtWater(p)) return;
		LAST_SIP.put(p.getUUID(), now);
		drink(p, UsConfig.HAND_SIP);
		infect(p, UsConfig.SICK_RAW);
		p.swing(InteractionHand.MAIN_HAND, true);
		p.playSound(SoundEvents.GENERIC_DRINK.value(), 0.6f, 1.0f);
	}

	private static boolean lookingAtWater(ServerPlayer p) {
		HitResult hr = p.pick(p.blockInteractionRange(), 1.0f, true);
		if (hr.getType() != HitResult.Type.BLOCK || !(hr instanceof BlockHitResult bhr)) return false;
		return p.level().getFluidState(bhr.getBlockPos()).is(FluidTags.WATER);
	}

	// ===================== ろ過 =====================

	private static InteractionResult tryFilter(Player player, Level level, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		ItemStack main = player.getItemInHand(InteractionHand.MAIN_HAND);
		ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
		if (!main.is(UsItems.WATER_FILTER) || !off.is(UsItems.WATER_POT_RAW)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(UsItems.WATER_POT_FILTERED));
		main.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
		player.playSound(SoundEvents.BOTTLE_FILL, 1.0f, 1.0f);
		return InteractionResult.SUCCESS;
	}

	// ===================== 毎tick =====================

	private static void tickServer(MinecraftServer server) {
		int tc = server.getTickCount();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!isBodyActive(p)) {
				PENDING_EAT.remove(p.getUUID());
				continue;
			}
			BodyState b = Body.get(p);
			tickThirst(p, b);
			tickStomach(p, b);
			tickEat(p);
			if (tc % 20 == 0) tickSecond(p, b);
			tickTempDamage(p, b);
			if (tc % SYNC_INTERVAL == 0) {
				ServerPlayNetworking.send(p, new BodySyncPayload(b.thirst, b.temp, b.stomachTicks, b.flags));
			}
		}
	}

	private static void tickThirst(ServerPlayer p, BodyState b) {
		boolean heatstroke = BodyLogic.stageOf(b.temp) >= 3;
		b.thirst = Math.max(0f, b.thirst - BodyLogic.thirstDrainPerTick(p.isSprinting(), b.temp, b.stomachTicks > 0, heatstroke));
		if (b.thirst <= 0f) {
			b.timerA++;
			if (b.timerA >= UsConfig.THIRST_DAMAGE_INTERVAL) {
				b.timerA = 0;
				p.hurtServer(p.level(), p.level().damageSources().generic(), UsConfig.THIRST_DAMAGE);
			}
		} else {
			b.timerA = 0;
		}
		if (b.thirst < UsConfig.THIRST_NO_SPRINT_BELOW && p.isSprinting()) p.setSprinting(false);
	}

	private static void tickStomach(ServerPlayer p, BodyState b) {
		if (b.stomachTicks <= 0) {
			b.stomachTicks = 0;
			b.timerC = 0;
			return;
		}
		b.stomachTicks--;
		// 空腹の減り×3（バニラぶんの2倍を足す。目安値）
		p.getFoodData().addExhaustion(STOMACH_EXHAUST_PER_TICK + (p.isSprinting() ? STOMACH_EXHAUST_SPRINT_PER_TICK : 0f));
		b.timerC++;
		if (b.timerC >= UsConfig.STOMACH_NAUSEA_INTERVAL) {
			b.timerC = 0;
			p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, UsConfig.STOMACH_NAUSEA_TICKS, 0, false, false, true));
			if (p.level().getRandom().nextFloat() < UsConfig.VOMIT_CHANCE_PER_MIN) {
				b.thirst = Math.max(0f, b.thirst - UsConfig.VOMIT_THIRST);
				var food = p.getFoodData();
				food.setFoodLevel(Math.max(0, food.getFoodLevel() - UsConfig.VOMIT_FOOD));
				actionBar(p, "うっ…吐いてしまった");
			}
		}
	}

	/** 生肉を食べ終わったらその確率で腹痛。食べ終わりは「残り1tick → 使用中でなくなりスタックが減る」で検出。 */
	private static void tickEat(ServerPlayer p) {
		UUID id = p.getUUID();
		PendingEat pend = PENDING_EAT.get(id);
		if (p.isUsingItem()) {
			ItemStack u = p.getUseItem();
			if (BodyLogic.rawFoodSickChance(u.getItem()) > 0f && p.getUseItemRemainingTicks() <= 1) {
				PENDING_EAT.put(id, new PendingEat(u.getItem(), p.getUsedItemHand(), u.getCount()));
			} else if (pend != null) {
				PENDING_EAT.remove(id);
			}
		} else if (pend != null) {
			PENDING_EAT.remove(id);
			ItemStack now = p.getItemInHand(pend.hand());
			if (now.isEmpty() || !now.is(pend.item()) || now.getCount() < pend.count()) {
				infect(p, BodyLogic.rawFoodSickChance(pend.item()));
			}
		}
	}

	// ===================== 1秒ごと（体温・段階・効果） =====================

	private static void tickSecond(ServerPlayer p, BodyState b) {
		ServerLevel level = p.level();
		BlockPos pos = p.blockPosition();

		boolean overworld = level.dimension() == Level.OVERWORLD;
		boolean sky = overworld && level.canSeeSky(pos);
		long t = Math.floorMod(level.getOverworldClockTime(), (long) UsConfig.DAY_TICKS);
		boolean day = !(t >= NIGHT_START && t < NIGHT_END);
		boolean rain = level.isRainingAt(pos);
		float biomeTemp = level.getBiome(pos).value().getBaseTemperature();
		boolean wet = p.isInWaterOrRain();
		boolean inWater = p.isInWater();
		int leather = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (isLeather(p.getItemBySlot(slot))) leather++;
		}
		boolean hat = isLeather(p.getItemBySlot(EquipmentSlot.HEAD));
		boolean nearFire = nearLitCampfire(level, pos);

		float old = b.temp;
		b.temp = BodyLogic.tempNext(old, new BodyLogic.TempEnv(sky, day, rain, biomeTemp, wet, inWater, leather, hat, b.thirst, nearFire));

		int oldStage = BodyLogic.stageOf(old);
		int stage = BodyLogic.stageOf(b.temp);
		announceStage(p, oldStage, stage);

		int flags = BodyLogic.stageFlag(stage);
		if (b.stomachTicks > 0) flags |= BodyState.FLAG_STOMACH;
		if (wet) flags |= BodyState.FLAG_WET;
		if (nearFire) flags |= BodyState.FLAG_NEAR_FIRE;
		if (b.thirst < UsConfig.HEAT_THIRSTY_BELOW) flags |= BodyState.FLAG_THIRSTY;
		b.flags = flags;

		applyEffects(p, stage);
	}

	private static boolean isLeather(ItemStack s) {
		return s.is(Items.LEATHER_HELMET) || s.is(Items.LEATHER_CHESTPLATE) || s.is(Items.LEATHER_LEGGINGS) || s.is(Items.LEATHER_BOOTS);
	}

	private static boolean nearLitCampfire(ServerLevel level, BlockPos center) {
		int r = UsConfig.FIRE_WARM_RADIUS;
		for (BlockPos q : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (CampfireBlock.isLitCampfire(level.getBlockState(q))) return true;
		}
		return false;
	}

	private static void announceStage(ServerPlayer p, int oldStage, int stage) {
		if (stage == 0) return;
		boolean entered = Integer.signum(stage) != Integer.signum(oldStage) || Math.abs(stage) > Math.abs(oldStage);
		if (!entered) return;
		switch (stage) {
			case 1 -> actionBar(p, "暑い…日陰に入ろう");
			case 2 -> actionBar(p, "熱疲労だ…動きが鈍くなってきた");
			case 3 -> {
				actionBar(p, "熱中症だ！");
				Stats.add(p, Stats.HEATSTROKE, 1);
			}
			case -1 -> actionBar(p, "体が冷えてきた");
			case -2 -> {
				actionBar(p, "低体温だ…体が動かない");
				Stats.add(p, Stats.HYPOTHERMIA, 1);
			}
			case -3 -> actionBar(p, "凍えて死にそうだ…");
			default -> {}
		}
	}

	private static void applyEffects(ServerPlayer p, int stage) {
		if (stage == 2 || stage == 3) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, EFFECT_TICKS, 0, false, false, true));
		}
		if (stage == 3) {
			p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, HEATSTROKE_NAUSEA_TICKS, 0, false, false, true));
		}
		if (stage <= -2) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, EFFECT_TICKS, 0, false, false, true));
			p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, EFFECT_TICKS, 0, false, false, true));
		}
	}

	private static void tickTempDamage(ServerPlayer p, BodyState b) {
		int stage = BodyLogic.stageOf(b.temp);
		if (Math.abs(stage) < 3) {
			b.timerB = 0;
			return;
		}
		b.timerB++;
		if (b.timerB >= UsConfig.TEMP_DAMAGE_INTERVAL) {
			b.timerB = 0;
			var sources = p.level().damageSources();
			p.hurtServer(p.level(), stage > 0 ? sources.generic() : sources.freeze(), UsConfig.TEMP_DAMAGE);
		}
	}
}
