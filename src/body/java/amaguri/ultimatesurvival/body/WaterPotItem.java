package amaguri.ultimatesurvival.body;

import net.minecraft.world.item.Item;

/** 水の入った土器（生水・ろ過・煮沸）。飲む処理は body 担当が書き足す。Kind は変えない。 */
public class WaterPotItem extends Item {
	public enum Kind { RAW, FILTERED, BOILED }

	public final Kind kind;

	public static Item.Properties props() {
		return new Item.Properties().stacksTo(1);
	}

	public WaterPotItem(Item.Properties props, Kind kind) {
		super(props);
		this.kind = kind;
	}
}
