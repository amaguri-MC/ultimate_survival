package amaguri.ultimatesurvival;

import amaguri.ultimatesurvival.challenge.LeafBedBlock;
import amaguri.ultimatesurvival.fire.FirePitBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** ブロック。性質（props）は各担当のブロッククラスの static props() が決める。 */
public final class UsBlocks {
	public static final Block FIRE_PIT = register("fire_pit", FirePitBlock::new, FirePitBlock.props());
	public static final Block LEAF_BED = register("leaf_bed", LeafBedBlock::new, LeafBedBlock.props());

	private UsBlocks() {}

	public static ResourceKey<Block> key(String path) {
		return ResourceKey.create(Registries.BLOCK, UltimateSurvival.id(path));
	}

	private static Block register(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = key(path);
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	public static void init() {}
}
