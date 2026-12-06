package amaguri.ultimatesurvival.challenge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 寝床（草と葉を敷いた低い寝床）。状態は持たない（art は単一モデル）。
 * 夜に右クリックで眠る。眠り続けるための判定は challenge.mixin.LivingEntityBedMixin、
 * 眠り始めの処理は challenge.mixin.ServerPlayerBedMixin（バニラの startSleepInBed は BedBlock 前提のため）。
 */
public class LeafBedBlock extends Block {
	public static final MapCodec<LeafBedBlock> CODEC = simpleCodec(LeafBedBlock::new);
	/** 高さ 3/16 の板。 */
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

	public static BlockBehaviour.Properties props() {
		return BlockBehaviour.Properties.of().strength(0.3f).sound(SoundType.GRASS).noOcclusion();
	}

	public LeafBedBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
		BedRule rule = level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, pos);
		if (!rule.canSleep(level)) {
			sp.sendOverlayMessage(Component.literal("夜にならないと眠れない"));
			return InteractionResult.SUCCESS;
		}
		sp.startSleepInBed(pos).ifLeft(problem -> {
			if (problem.message() != null) sp.sendOverlayMessage(problem.message());
		});
		return InteractionResult.SUCCESS;
	}
}
