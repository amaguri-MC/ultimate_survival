package amaguri.ultimatesurvival;

import amaguri.ultimatesurvival.body.ClayPotItem;
import amaguri.ultimatesurvival.body.WaterPotItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/** 全アイテム（agent/CONTRACT.md の表と同じ）。 */
public final class UsItems {
	public static final List<Item> ALL = new ArrayList<>();

	public static final Item STEEL_KNIFE = register("steel_knife", Item::new,
		new Item.Properties().sword(ToolMaterial.IRON, 1.0F, -2.0F).durability(UsConfig.KNIFE_DURABILITY));
	public static final Item PEBBLE = simple("pebble");
	public static final Item PLANT_FIBER = simple("plant_fiber");
	public static final Item CORDAGE = simple("cordage");
	public static final Item STONE_AXE_HEAD = simple("stone_axe_head");
	public static final Item STONE_AXE = register("stone_axe", Item::new,
		new Item.Properties().axe(ToolMaterial.STONE, 6.0F, -3.2F));
	public static final Item FIREWOOD = simple("firewood");
	public static final Item KINDLING = simple("kindling");
	public static final Item FEATHER_STICK = simple("feather_stick");
	public static final Item BOW_DRILL = register("bow_drill", Item::new,
		new Item.Properties().durability(UsConfig.BOW_DRILL_DURABILITY));
	public static final Item WOODEN_SPEAR = register("wooden_spear", Item::new,
		new Item.Properties().sword(ToolMaterial.WOOD, 3.0F, -2.6F));
	public static final Item RAW_CLAY_POT = register("raw_clay_pot", Item::new, new Item.Properties().stacksTo(16));
	public static final Item CLAY_POT = register("clay_pot", ClayPotItem::new, ClayPotItem.props());
	public static final Item WATER_POT_RAW = register("water_pot_raw", p -> new WaterPotItem(p, WaterPotItem.Kind.RAW), WaterPotItem.props());
	public static final Item WATER_POT_FILTERED = register("water_pot_filtered", p -> new WaterPotItem(p, WaterPotItem.Kind.FILTERED), WaterPotItem.props());
	public static final Item WATER_POT_BOILED = register("water_pot_boiled", p -> new WaterPotItem(p, WaterPotItem.Kind.BOILED), WaterPotItem.props());
	public static final Item WATER_FILTER = register("water_filter", Item::new,
		new Item.Properties().durability(UsConfig.WATER_FILTER_USES));
	public static final Item LEAF_BED = register("leaf_bed", p -> new BlockItem(UsBlocks.LEAF_BED, p),
		new Item.Properties().useBlockDescriptionPrefix());

	private UsItems() {}

	public static ResourceKey<Item> key(String path) {
		return ResourceKey.create(Registries.ITEM, UltimateSurvival.id(path));
	}

	private static Item simple(String path) {
		return register(path, Item::new, new Item.Properties());
	}

	private static Item register(String path, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = key(path);
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
		if (item instanceof BlockItem bi) bi.registerBlocks(Item.BY_BLOCK, item);
		ALL.add(item);
		return item;
	}

	public static void init() {}
}
