package amaguri.ultimatesurvival.craft.mixin;

import amaguri.ultimatesurvival.craft.CraftSeal;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 作業台とインベントリ2x2はどちらも CraftingMenu.slotChangedCraftingGrid で完成品を更新する。
 * 更新後に完成品を常に空にし、クライアントにも空を送る（完成品スロットが空なので shift クリックでも取れない）。
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingGridMixin {
	@Inject(method = "slotChangedCraftingGrid", at = @At("RETURN"))
	private static void us$sealResult(AbstractContainerMenu menu, ServerLevel level, Player player,
			CraftingContainer craftSlots, ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipe, CallbackInfo ci) {
		if (resultSlots.getItem(0).isEmpty()) return;
		resultSlots.setItem(0, ItemStack.EMPTY);
		menu.setRemoteSlot(0, ItemStack.EMPTY);
		if (player instanceof ServerPlayer sp) {
			sp.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), 0, ItemStack.EMPTY));
			CraftSeal.onBlocked(sp);
		}
	}
}
