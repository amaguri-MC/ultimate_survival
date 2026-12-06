package amaguri.ultimatesurvival.craft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** インベントリの数える・減らす・渡す。 */
final class Inv {
	private Inv() {}

	static int count(Player p, Item item) {
		Inventory inv = p.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) n += s.getCount();
		}
		return n;
	}

	/** n 個まで減らす（足りなければあるだけ）。 */
	static void remove(Player p, Item item, int n) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (!s.is(item)) continue;
			int take = Math.min(n, s.getCount());
			s.shrink(take);
			n -= take;
		}
	}

	static void give(ServerPlayer p, ItemStack stack) {
		p.getInventory().add(stack);
		if (!stack.isEmpty()) p.drop(stack, false);
	}

	static void give(ServerPlayer p, Item item, int n) {
		give(p, new ItemStack(item, n));
	}
}
