package amaguri.ultimatesurvival.body;

import amaguri.ultimatesurvival.UsItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 土器（空）。水に向けて使うと生水の土器（1個ずつ）。 */
public class ClayPotItem extends Item {
	public static Item.Properties props() {
		return new Item.Properties().stacksTo(16);
	}

	public ClayPotItem(Item.Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
		if (!level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;

		ItemStack stack = player.getItemInHand(hand);
		ItemStack filled = new ItemStack(UsItems.WATER_POT_RAW);
		if (stack.getCount() <= 1) {
			player.setItemInHand(hand, filled);
		} else {
			stack.shrink(1);
			if (!player.getInventory().add(filled)) player.drop(filled, false);
		}
		player.playSound(SoundEvents.BOTTLE_FILL, 1.0f, 1.0f);
		return InteractionResult.SUCCESS;
	}
}
