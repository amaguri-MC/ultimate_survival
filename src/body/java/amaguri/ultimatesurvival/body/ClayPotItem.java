package amaguri.ultimatesurvival.body;

import net.minecraft.world.item.Item;

/** 土器（空）。水に向けて右クリックで生水を汲む処理は body 担当が書き足す。 */
public class ClayPotItem extends Item {
	public static Item.Properties props() {
		return new Item.Properties().stacksTo(16);
	}

	public ClayPotItem(Item.Properties props) {
		super(props);
	}
}
