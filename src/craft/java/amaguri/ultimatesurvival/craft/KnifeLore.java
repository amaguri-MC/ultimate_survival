package amaguri.ultimatesurvival.craft;

import amaguri.ultimatesurvival.KnifeData;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * ナイフのツールチップ。ItemTooltipCallback はクライアント専用なので、
 * サーバーで1秒ごとに持ち物のナイフの lore（切れ味 n/100・なまくら）を更新する。
 */
public final class KnifeLore {
	private KnifeLore() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) refresh(p);
		});
	}

	private static void refresh(ServerPlayer p) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (KnifeData.isKnife(s)) update(s);
		}
	}

	static void update(ItemStack knife) {
		int sharp = KnifeData.getSharp(knife);
		boolean dull = CraftRules.isDullSharp(sharp);
		ItemLore cur = knife.get(DataComponents.LORE);
		String curSig = "";
		if (cur != null) {
			StringBuilder sb = new StringBuilder();
			for (Component c : cur.lines()) sb.append(c.getString()).append('|');
			curSig = sb.toString();
		}
		String want = CraftRules.sharpLine(sharp) + "|" + (dull ? CraftRules.dullLine() + "|" : "");
		if (curSig.equals(want)) return;
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(CraftRules.sharpLine(sharp)).withStyle(dull ? ChatFormatting.RED : ChatFormatting.GRAY));
		if (dull) lines.add(Component.literal(CraftRules.dullLine()).withStyle(ChatFormatting.RED));
		knife.set(DataComponents.LORE, new ItemLore(lines));
	}
}
