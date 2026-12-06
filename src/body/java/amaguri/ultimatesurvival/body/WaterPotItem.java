package amaguri.ultimatesurvival.body;

import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.UsItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.Level;

/** 水の入った土器（生水・ろ過・煮沸）。飲むと渇き回復・腹痛判定・空の土器に戻る。Kind は変えない。 */
public class WaterPotItem extends Item {
	public enum Kind { RAW, FILTERED, BOILED }

	public final Kind kind;

	public static Item.Properties props() {
		return new Item.Properties().stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK);
	}

	public WaterPotItem(Item.Properties props, Kind kind) {
		super(props);
		this.kind = kind;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
			BodyInit.drink(sp, UsConfig.POT_DRINK);
			BodyInit.infect(sp, BodyLogic.waterSickChance(kind));
		}
		// 飲み切ったら空の土器を返す（クリエイティブで減らなかったときはそのまま）
		if (result.isEmpty()) return new ItemStack(UsItems.CLAY_POT);
		return result;
	}
}
