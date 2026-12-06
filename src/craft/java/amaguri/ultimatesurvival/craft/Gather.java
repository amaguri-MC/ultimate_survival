package amaguri.ultimatesurvival.craft;

import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** 採取（草→繊維、葉→棒、砂利→火打ち石）と、原木を斧以外で壊せなくする処理。 */
public final class Gather {
	private static final int LOG_MESSAGE_COOLDOWN = 20;
	private static final Map<UUID, Long> LAST_LOG_MESSAGE = new HashMap<>();

	private Gather() {}

	static void init() {
		LootTableEvents.MODIFY_DROPS.register((table, ctx, drops) -> {
			BlockState state = ctx.getOptionalParameter(LootContextParams.BLOCK_STATE);
			if (state == null) return;
			RandomSource r = ctx.getRandom();
			if (CraftRules.isGrassPlant(state.getBlock())) {
				if (CraftRules.roll(UsConfig.FIBER_FROM_GRASS, r.nextFloat())) drops.add(new ItemStack(UsItems.PLANT_FIBER));
			} else if (state.is(BlockTags.LEAVES)) {
				if (CraftRules.roll(UsConfig.STICK_FROM_LEAVES, r.nextFloat())) drops.add(new ItemStack(Items.STICK));
			} else if (state.is(net.minecraft.world.level.block.Blocks.GRAVEL)) {
				// バニラの火打ち石（10%）に加えて 35% を追加で落とす
				if (CraftRules.roll(UsConfig.FLINT_FROM_GRAVEL, r.nextFloat())) drops.add(new ItemStack(Items.FLINT));
			}
		});

		// サーバー側：叩き始めにお知らせ（掘り速度0は PlayerDestroySpeedMixin）
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			BlockState state = level.getBlockState(pos);
			if (cannotBreakLog(sp, state)) notifyLog(sp);
			return InteractionResult.PASS;
		});
		// 念のための保険（掘り速度0をすり抜けた破壊を止める）
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (!cannotBreakLog(player, state)) return true;
			if (player instanceof ServerPlayer sp) notifyLog(sp);
			return false;
		});
	}

	/** 原木を斧以外で壊そうとしているか（クリエイティブは除く）。 */
	public static boolean cannotBreakLog(Player player, BlockState state) {
		if (!state.is(BlockTags.LOGS)) return false;
		if (player.isCreative()) return false;
		return !player.getMainHandItem().is(ItemTags.AXES);
	}

	private static void notifyLog(ServerPlayer sp) {
		long now = sp.level().getGameTime();
		Long last = LAST_LOG_MESSAGE.get(sp.getUUID());
		if (!CraftRules.cooldownReady(now, last == null ? -1L : last, LOG_MESSAGE_COOLDOWN)) return;
		LAST_LOG_MESSAGE.put(sp.getUUID(), now);
		sp.sendOverlayMessage(Component.literal(sp.getMainHandItem().isEmpty() ? "素手では木は切れない" : "斧がないと木は切れない"));
	}
}
