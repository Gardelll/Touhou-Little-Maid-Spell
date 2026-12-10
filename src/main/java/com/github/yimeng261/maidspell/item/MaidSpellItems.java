package com.github.yimeng261.maidspell.item;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.item.bauble.anchorCore.AnchorCore;
import com.github.yimeng261.maidspell.item.bauble.bleedingHeart.BleedingHeart;
import com.github.yimeng261.maidspell.item.bauble.chaosBook.ChaosBook;
import com.github.yimeng261.maidspell.item.bauble.doubleHeartChain.DoubleHeartChain;
import com.github.yimeng261.maidspell.item.bauble.dreamCatCrystal.DreamCatCrystal;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocket;
import com.github.yimeng261.maidspell.item.bauble.floatingFoxLeaf.FloatingFoxLeaf;
import com.github.yimeng261.maidspell.item.bauble.flowCore.FlowCore;
import com.github.yimeng261.maidspell.item.bauble.fragrantIngenuity.FragrantIngenuity;
import com.github.yimeng261.maidspell.item.bauble.hairpin.Hairpin;
import com.github.yimeng261.maidspell.item.bauble.moltenFoxLeaf.MoltenFoxLeaf;
import com.github.yimeng261.maidspell.item.bauble.quickChantRing.QuickChantRing;
import com.github.yimeng261.maidspell.item.bauble.rockCrystal.RockCrystal;
import com.github.yimeng261.maidspell.item.bauble.silverCercis.SilverCercis;
import com.github.yimeng261.maidspell.item.bauble.soulBook.SoulBook;
import com.github.yimeng261.maidspell.item.bauble.spellCore.SpellEnhancementCore;
import com.github.yimeng261.maidspell.item.bauble.spellOverlimitCore.SpellOverlimitCore;
import com.github.yimeng261.maidspell.item.bauble.spellRangeTable.SpellRangeTable;
import com.github.yimeng261.maidspell.item.bauble.springBloomReturn.SpringBloomReturn;
import com.github.yimeng261.maidspell.item.bauble.springRing.SpringRing;
import com.github.yimeng261.maidspell.item.bauble.staranchorPearl.StaranchorPearl;
import com.github.yimeng261.maidspell.item.bauble.transmogNecklace.TransmogNecklace;
import com.github.yimeng261.maidspell.item.bauble.woundRimeBlade.WoundRimeBlade;
import com.github.yimeng261.maidspell.item.common.OwnerClearTool;
import com.github.yimeng261.maidspell.block.MaidSpellBlocks;
import com.github.yimeng261.maidspell.item.block.JingxuYoulanItem;
import com.github.yimeng261.maidspell.item.block.ScarletZhuhuaItem;
import com.github.yimeng261.maidspell.item.block.StarGlowFlowerClusterItem;
import com.github.yimeng261.maidspell.item.block.SuppressionStoneItem;
import com.github.yimeng261.maidspell.item.block.YueLinglanItem;
import com.github.yimeng261.maidspell.item.common.NebulaCoreItem;
import com.github.yimeng261.maidspell.item.common.RetreatImprintItem;
import com.github.yimeng261.maidspell.item.common.StarwatchCompassItem;
import com.github.yimeng261.maidspell.item.common.WindSeekingBell.WindSeekingBell;
import com.github.yimeng261.maidspell.item.taskIcon.FarTaskIcon;
import com.github.yimeng261.maidspell.item.taskIcon.MeleeTaskIcon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 女仆法术饰品物品注册
 */
public class MaidSpellItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MaidSpellMod.MOD_ID);

    public static final DeferredItem<Item> SPELL_ENHANCEMENT_CORE = ITEMS.register("spell_enhancement_core", SpellEnhancementCore::new);
    public static final DeferredItem<Item> BLEEDING_HEART = ITEMS.register("bleeding_heart", BleedingHeart::new);
    public static final DeferredItem<Item> FLOW_CORE = ITEMS.register("flow_core", FlowCore::new);
    public static final DeferredItem<Item> QUICK_CHANT_RING = ITEMS.register("quick_chant_ring", QuickChantRing::new);
    public static final DeferredItem<Item> SPRING_RING = ITEMS.register("spring_ring", SpringRing::new);
    public static final DeferredItem<Item> DOUBLE_HEART_CHAIN = ITEMS.register("double_heart_chain", DoubleHeartChain::new);
    public static final DeferredItem<Item> ROCK_CRYSTAL = ITEMS.register("rock_crystal", RockCrystal::new);
    public static final DeferredItem<Item> SLIVER_CERCIS = ITEMS.register("sliver_cercis", SilverCercis::new);
    public static final DeferredItem<Item> HAIRPIN = ITEMS.register("hairpin", Hairpin::new);
    public static final DeferredItem<Item> TRANSMOG_NECKLACE = ITEMS.register("transmog_necklace", TransmogNecklace::new);
    public static final DeferredItem<Item> CHAOS_BOOK = ITEMS.register("chaos_book", ChaosBook::new);
    public static final DeferredItem<Item> SOUL_BOOK = ITEMS.register("soul_book", SoulBook::new);
    public static final DeferredItem<Item> ENDER_POCKET = ITEMS.register("ender_pocket", EnderPocket::new);
    public static final DeferredItem<Item> FLOATING_FOX_LEAF = ITEMS.register("floating_fox_leaf", FloatingFoxLeaf::new);
    public static final DeferredItem<Item> MOLTEN_FOX_LEAF = ITEMS.register("molten_fox_leaf", MoltenFoxLeaf::new);
    public static final DeferredItem<Item> WOUND_RIME_BLADE = ITEMS.register("wound_rime_blade", WoundRimeBlade::new);
    public static final DeferredItem<Item> ANCHOR_CORE = ITEMS.register("anchor_core", AnchorCore::new);
    public static final DeferredItem<Item> SPELL_OVERLIMIT_CORE = ITEMS.register("spell_overlimit_core", SpellOverlimitCore::new);
    public static final DeferredItem<Item> SPELL_RANGE_TABLE = ITEMS.register("spell_range_table", SpellRangeTable::new);
    public static final DeferredItem<Item> SPRING_BLOOM_RETURN = ITEMS.register("spring_bloom_return", SpringBloomReturn::new);
    public static final DeferredItem<Item> FRAGRANT_INGENUITY = ITEMS.register("fragrant_ingenuity", FragrantIngenuity::new);
    public static final DeferredItem<Item> DREAM_CAT_CRYSTAL = ITEMS.register("dream_cat_crystal", DreamCatCrystal::new);
    // 星锚珍珠：玩家右键获得 35 秒虚空漫步，女仆佩戴可代挡虚空伤害并消耗耐久
    public static final DeferredItem<Item> STARANCHOR_PEARL = ITEMS.register("staranchor_pearl", StaranchorPearl::new);
    // 管理员工具
    public static final DeferredItem<Item> OWNER_CLEAR_TOOL = ITEMS.register("owner_clear_tool", OwnerClearTool::new);

    // 星云核心：目前没有获取途径，也不是任何配方的材料
    public static final DeferredItem<Item> NEBULA_CORE = ITEMS.register("nebula_core", NebulaCoreItem::new);

    // 寻风之铃
    public static final DeferredItem<Item> WIND_SEEKING_BELL = ITEMS.register("wind_seeking_bell", WindSeekingBell::new);
    public static final DeferredItem<Item> RETREAT_IMPRINT = ITEMS.register("retreat_imprint", RetreatImprintItem::new);

    // 观星罗盘：在末地指向星途终岸
    public static final DeferredItem<Item> STARWATCH_COMPASS = ITEMS.register("starwatch_compass", StarwatchCompassItem::new);

    // 星途终岸与星之魔女战斗曲的音乐唱片，曲目由 jukebox_song 数据定义。
    public static final DeferredItem<Item> MUSIC_DISC_STELLAR_ENDSHORE =
        ITEMS.register("music_disc_stellar_endshore", id -> new Item(musicDiscProperties(id, "stellar_endshore")));
    public static final DeferredItem<Item> MUSIC_DISC_CONCERTO_NO_10_B_MINOR =
        ITEMS.register("music_disc_concerto_no_10_b_minor", id -> new Item(musicDiscProperties(id, "concerto_no_10_b_minor")));

    public static final DeferredItem<Item> SCARLET_ZHUHUA = ITEMS.register("scarlet_zhuhua",
        id -> new ScarletZhuhuaItem(MaidSpellBlocks.SCARLET_ZHUHUA.get(), id));
    public static final DeferredItem<Item> YUE_LINGLAN = ITEMS.register("yue_linglan",
        id -> new YueLinglanItem(MaidSpellBlocks.YUE_LINGLAN.get(), id));
    public static final DeferredItem<Item> JINGXU_YOULAN = ITEMS.register("jingxu_youlan",
        id -> new JingxuYoulanItem(MaidSpellBlocks.JINGXU_YOULAN.get(), id));
    public static final DeferredItem<Item> STAR_GLOW_FLOWER_CLUSTER = ITEMS.register("star_glow_flower_cluster",
        id -> new StarGlowFlowerClusterItem(MaidSpellBlocks.STAR_GLOW_FLOWER_CLUSTER.get(), id));
    public static final DeferredItem<Item> SUPPRESSION_STONE = ITEMS.register("suppression_stone",
        id -> new SuppressionStoneItem(MaidSpellBlocks.SUPPRESSION_STONE.get(), id));
    public static final DeferredItem<Item> BLACK_FRAMED_GLASS = ITEMS.register("black_framed_glass",
        id -> new BlockItem(MaidSpellBlocks.BLACK_FRAMED_GLASS.get(), new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM, id))
            .useBlockDescriptionPrefix()));

    // 任务图标物品
    public static final DeferredItem<Item> MELEE_TASK_ICON = ITEMS.register("melee_task_icon", MeleeTaskIcon::new);
    public static final DeferredItem<Item> FAR_TASK_ICON = ITEMS.register("far_task_icon", FarTaskIcon::new);

    /**
     * 注册物品
     */
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

    private static Item.Properties musicDiscProperties(Identifier id, String song) {
        return new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM, id))
            .stacksTo(1).rarity(Rarity.RARE)
            .jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG,
                Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, song)));
    }

    public static String itemDesc(DeferredItem<Item> item) {
        return Util.makeDescriptionId("item", item.getId());
    }
}
