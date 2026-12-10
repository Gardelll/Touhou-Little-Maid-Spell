package com.github.yimeng261.maidspell.event;

import com.github.yimeng261.maidspell.item.MaidSpellItems;
import com.github.yimeng261.maidspell.item.bauble.anchorCore.AnchorCoreBauble;
import com.github.yimeng261.maidspell.item.bauble.dreamCatCrystal.DreamCatCrystalBauble;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketBauble;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketService;
import com.github.yimeng261.maidspell.item.bauble.silverCercis.SilverCercisBauble;
import com.github.yimeng261.maidspell.item.bauble.soulBook.SoulBookBauble;
import com.github.yimeng261.maidspell.item.bauble.springBloomReturn.SpringBloomReturnBauble;
import com.github.yimeng261.maidspell.item.bauble.woundRimeBlade.WoundRimeBladeBauble;
import com.github.yimeng261.maidspell.player.ChunkLoadingData;
import com.github.yimeng261.maidspell.api.entity.AnchoredEntityMaid;
import com.github.yimeng261.maidspell.utils.FriendlyDamageHealthGuard;
import com.github.yimeng261.maidspell.utils.MaidHardRemovalProtection;
import com.github.yimeng261.maidspell.utils.MaidReviveEffectCleanup;
import com.github.yimeng261.maidspell.utils.PersistentEntityLifecycleGuard;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import java.util.UUID;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAndItemTransformEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidBackpackChangeEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTamedEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Global;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.MaidOriginData;
import com.github.yimeng261.maidspell.spell.manager.AllianceManager;
import com.github.yimeng261.maidspell.spell.manager.BaubleStateManager;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import com.github.yimeng261.maidspell.task.SpellCombatMeleeTask;
import com.github.yimeng261.maidspell.utils.MaidSuppressionZone;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * 女仆法术事件处理器
 * 处理女仆生命周期相关的法术管理事件
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public class MaidSpellEventHandler {
    private static final Logger LOGGER = LogUtils.getLogger();
    // 女仆步高属性修饰符的UUID
    private static final Identifier MAID_STEP_HEIGHT_ID = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "maid_step_height");

    /**
     * 当女仆进入世界时，确保有对应的SpellBookManager
     * 同时更新背包处理器的女仆引用（魂符收放后特别重要）
     * 如果装备了锚定核心，启用区块加载
     */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel() instanceof ServerLevel serverLevel
                && PersistentEntityLifecycleGuard.conflictsWithLoadedEncounter(entity, serverLevel)) {
            LOGGER.warn("Rejecting duplicate loaded encounter entity {} in {}", entity.getUUID(), serverLevel.dimension().identifier());
            event.setCanceled(true);
            return;
        }
        if (entity instanceof EntityMaid maid && event.getLevel() instanceof ServerLevel serverLevel) {
            MinecraftServer server = serverLevel.getServer();
            if (server == null) {
                return;
            }
            // 区块加载时这个事件可能不在服务端主线程上触发；属性、法术管理器和区块加载的改动都交给主线程做
            server.execute(() -> {
                if (maid.isRemoved() || maid.level() != serverLevel) {
                    return;
                }
                MaidOriginData.maintainPresetEffects(maid);

                if (BaubleStateManager.hasBauble(maid, MaidSpellItems.ANCHOR_CORE)) {
                    if (maid.isAddedToLevel()) {
                        MaidHardRemovalProtection.rememberIfProtected(maid);
                    }
                    // 跨维度传送可能落在无人加载的区块，女仆不 tick 锚定核心就接不了手，先挂临时票据
                    if (!serverLevel.isPositionEntityTicking(maid.blockPosition())) {
                        AnchorCoreBauble.addTemporaryTicket(serverLevel, maid.chunkPosition());
                    }
                }

                SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
                manager.onMaidJoin(maid);

                Global.updateMaidInfo(maid, true);

                addStepHeightToMaid(maid);
            });
        }
    }

    @SubscribeEvent
    public static void onMaidInvPutOn(MaidBackpackChangeEvent.PutOn event) {
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) {
            return;
        }
        SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
        manager.addSpellItem(maid,event.getItemStack());
    }

    @SubscribeEvent
    public static void onMaidInvTakeOff(MaidBackpackChangeEvent.TakeOff event) {
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) {
            return;
        }
        SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
        manager.removeSpellItem(maid,event.getItemStack());
        LOGGER.debug("itemstack: {} take off", event.getItemStack());
    }

    /**
     * 玩家登录时把在场女仆重新登记到其名下，同步末影腰包数据并恢复女仆区块加载，
     * 检查并发送节日祝福
     */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (EntityMaid maid : Global.activeMaids) {
                Global.updateMaidInfo(maid, true);
            }

            // 为该玩家拥有的女仆恢复区块加载状态
            ChunkLoadingData.onOwnerLogin(player);
            restorePlayerMaidChunkLoading(player);

            try {
                // 始终推送一次，避免客户端保留旧列表。
                EnderPocketBauble.pushEnderPocketDataToClient(player);
            } catch (Exception e) {
                LOGGER.error("[MaidSpell] Failed to sync ender pocket data for player {} on login: {}",
                            player.getName().getString(), e.getMessage(), e);
            }

            // 检查并发送节日祝福
            try {
                FestivalGreetingManager.checkAndSendGreeting(player);
            } catch (Exception e) {
                LOGGER.error("[MaidSpell] Failed to check/send festival greeting for player {} on login: {}",
                        player.getName().getString(), e.getMessage(), e);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EnderPocketService.clearRemoteSession(player);
            ChunkLoadingData.onOwnerLogout(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EnderPocketService.clearRemoteSession(player);
        }
    }

    /**
     * 当女仆离开世界时释放运行时法术状态和区块加载；重新加入时会重建这些状态。
     */
    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof EntityMaid maid && !event.getLevel().isClientSide()) {
            SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
            cleanupMaidBaubleRuntimeState(maid.getUUID());

            MaidHardRemovalProtection.forgetRegistration(maid);

            MinecraftServer server = event.getLevel().getServer();
            if (server != null) {
                manager.onMaidLeave(maid, server);
            } else {
                manager.releaseMaidRuntimeReferences(maid);
            }

            if (shouldReleaseMaidChunkLoading(maid.getRemovalReason())) {
                MaidHardRemovalProtection.allowClientRemoval(maid);
                AnchorCoreBauble.disableChunkLoading(maid);
            }

            // 从全局女仆列表中移除，避免内存泄漏
            Global.updateMaidInfo(maid,false);
        }
    }

    /**
     * 监听女仆装备变化事件
     * 当女仆的主手或副手装备发生变化时，更新法术书管理器
     */
    @SubscribeEvent
    public static void onMaidEquip(LivingEquipmentChangeEvent event) {
        if(event.getEntity() instanceof EntityMaid maid && !maid.level().isClientSide()) {
            SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
            LOGGER.debug("[MaidSpell] from: {}, to: {}",event.getFrom(), event.getTo());
            if (!event.getFrom().isEmpty()) {
                manager.removeSpellItem(maid,event.getFrom());
            }
            if (!event.getTo().isEmpty()) {
                manager.addSpellItem(maid,event.getTo());
            }
        }
    }

    /**
     * 监听实体传送事件
     * 当女仆被传送时，更新其区块加载状态
     */
    @SubscribeEvent
    public static void onEntityTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof EntityMaid maid && !maid.level().isClientSide()) {
            try {
                AnchoredEntityMaid anchoredEntityMaid = (AnchoredEntityMaid) maid;
                // 检查女仆是否装备了锚定核心
                if (anchoredEntityMaid.maidSpell$isAnchored()) {
                    UUID maidId = maid.getUUID();
                    Global.LOGGER.debug("检测到女仆 {} 传送事件，准备更新区块加载", maidId);

                    // 预加载目标区块
                    if(maid.level() instanceof ServerLevel level) {
                        ChunkPos chunkPos = new ChunkPos(SectionPos.blockToSectionCoord(event.getTargetX()), SectionPos.blockToSectionCoord(event.getTargetZ()));
                        AnchorCoreBauble.addTemporaryTicket(level, chunkPos);
                        Global.LOGGER.debug("预加载女仆 {} 传送目标区块", maidId);
                    }

                }
            } catch (Exception e) {
                Global.LOGGER.error("处理女仆传送事件时发生错误: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * 监听女仆tick事件
     * 在每个tick中处理法术相关逻辑
     */
    @SubscribeEvent
    public static void onMaidTick(MaidTickEvent event) {
        EntityMaid maid = event.getMaid();
        if (!maid.level().isClientSide()) {
            try {
                SpellBookManager manager = SpellBookManager.getOrCreateManager(maid);
                manager.tick(maid);
                if (maid.tickCount % 2 == 0) {
                    if (BaubleStateManager.hasBauble(maid, MaidSpellItems.ANCHOR_CORE)) {
                        MaidHardRemovalProtection.rememberProtected(maid);
                    }
                }
                if(maid.tickCount%20 == 0){
                    MaidOriginData.maintainPresetEffects(maid);
                    boolean isMaidSpellTask = SpellCombatMeleeTask.UID.getNamespace().equals(maid.getTask().getUid().getNamespace());
                    if(maid.isNoAi() && isMaidSpellTask){
                        maid.setNoAi(false);
                    }
                    // 主人变更不一定触发驯服事件，定期刷新全局女仆表
                    Global.updateMaidInfo(maid, true);
                }
            } catch (Exception e) {
                LOGGER.error("Error in maid tick handler for maid {}: {}",
                    maid.getName().getString(), e.getMessage(), e);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityHurt(LivingIncomingDamageEvent event) {
        Entity entity = event.getEntity();
        Entity source = event.getSource().getEntity();
        if(source instanceof EntityMaid maid){
            processorPre(event, maid);
        }

        if(entity instanceof EntityMaid maid){
            Global.commonHurtCalc.forEach(function -> function.apply(event, maid));

            Global.baubleHurtEventHandlers.forEach((item, func) -> {
                if(BaubleStateManager.hasBauble(maid, item)){
                    func.apply(event, maid);
                }
            });
        }

        if(entity instanceof Player player){
            Global.playerDamageHandlers.forEach(func -> func.apply(event, player));
        }
    }


    @SubscribeEvent
    public static void onEntityDamagePre(LivingDamageEvent.Pre event) {
        Entity direct = event.getSource().getDirectEntity();
        Entity source = event.getSource().getEntity();
        if (source instanceof EntityMaid maid) {
            processorDamagePre(event, maid);
        } else if (direct instanceof EntityMaid maid) {
            processorDamagePre(event, maid);
        }
    }

    @SubscribeEvent
    public static void onEntityDamage(LivingDamageEvent.Post event) {
        Entity direct = event.getSource().getDirectEntity();
        Entity source = event.getSource().getEntity();
        if(source instanceof EntityMaid maid){
            processorAft(event, maid);
        }else if(direct instanceof EntityMaid maid){
            processorAft(event, maid);
        }
    }

    @SubscribeEvent
    public static void onMaidEffectAdded(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof EntityMaid maid) {
            Global.baubleEffectAddedHandlers.forEach((item, func) -> {
                if(BaubleStateManager.hasBauble(maid,item)){
                    func.apply(event, maid);
                }
            });
        }
    }



    /**
     * 压制区里的女仆饰品效果不生效。
     *
     * <p>在饰品分发口统一拦截，新增饰品无需逐个判断。
     */
    private static boolean suppressed(EntityMaid maid) {
        return MaidSuppressionZone.suppresses(maid);
    }

    private static void processorDamagePre(LivingDamageEvent.Pre event, EntityMaid maid) {
        if (suppressed(maid)) {
            return;
        }
        Global.baubleDamagePreHandlers.forEach((item, func) -> {
            if (BaubleStateManager.hasBauble(maid, item)) {
                func.apply(event, maid);
            }
        });
    }

    private static void processorAft(LivingDamageEvent.Post event, EntityMaid maid) {
        if (suppressed(maid)) {
            return;
        }
        Global.baubleDamageHandlers.forEach((item, func) -> {
            if(BaubleStateManager.hasBauble(maid, item)){
                func.apply(event, maid);
            }
        });
    }

    private static void processorPre(LivingIncomingDamageEvent event, EntityMaid maid) {
        if (suppressed(maid)) {
            return;
        }
        Global.commonHurtHandlers.forEach(function -> function.apply(event, maid));

        Global.baubleHurtHandlers.forEach((item, func) -> {
            if(BaubleStateManager.hasBauble(maid, item)){
                func.apply(event, maid);
            }
        });
    }

    /**
     * 当女仆死亡时处理饰品逻辑并清理数据
     */
    @SubscribeEvent
    public static void onMaidDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EntityMaid maid && !maid.level().isClientSide()) {
            // 先处理饰品的死亡事件

            Global.baubleDeathHandlers.forEach((item, func) -> {
                if(BaubleStateManager.hasBauble(maid,item)){
                    func.apply(event, maid);
                }
            });

        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onMaidNormalDeathCleanup(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof EntityMaid maid) || maid.level().isClientSide()) {
            return;
        }
        if (event.isCanceled()) {
            // 被复活取消的死亡：魂之书、破愈咒锋、紫荆银冠的运行态保持不变
            MaidReviveEffectCleanup.cleanupAfterCanceledDeath(maid);
            return;
        }

        AnchorCoreBauble.disableChunkLoading(maid);
        cleanupMaidBaubleRuntimeState(maid.getUUID());
        SpellBookManager.getOrCreateManager(maid).removeMaidData(maid);
        MaidReviveEffectCleanup.cleanupBeforeNormalDeath(maid);
        Global.updateMaidInfo(maid,false);
    }

    private static boolean shouldReleaseMaidChunkLoading(Entity.RemovalReason reason) {
        return reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER
                || reason == Entity.RemovalReason.CHANGED_DIMENSION
                || reason == Entity.RemovalReason.KILLED
                || reason == Entity.RemovalReason.DISCARDED;
    }

    /**
     * 为女仆添加步高属性，让她能够直接走上一格高的方块
     */
    private static void addStepHeightToMaid(EntityMaid maid) {
        try {
            // 获取步高属性实例，进行空检查
            var stepHeightAttribute = maid.getAttribute(Attributes.STEP_HEIGHT);
            if (stepHeightAttribute == null) {
                LOGGER.warn("Maid {} does not have step height attribute", maid.getName().getString());
                return;
            }

            // 检查女仆是否已经有步高属性修饰符，避免重复添加
            if (stepHeightAttribute.getModifier(MAID_STEP_HEIGHT_ID) == null) {
                // 添加1.0的步高增加，让女仆能走上一格高的方块
                AttributeModifier stepHeightModifier = new AttributeModifier(
                        MAID_STEP_HEIGHT_ID,
                    1.0,
                    AttributeModifier.Operation.ADD_VALUE
                );

                stepHeightAttribute.addPermanentModifier(stepHeightModifier);
                LOGGER.debug("Added step height attribute to maid: {}", maid.getName().getString());
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to add step height attribute to maid {}: {}",
                maid.getName().getString(), e.getMessage());
        }
    }

    @SubscribeEvent
    public static void onMaidTamed(MaidTamedEvent event) {
        EntityMaid maid = event.getMaid();
        Player player = event.getPlayer();

        if (!player.level().isClientSide()) {
            Global.updateMaidInfo(maid, true);
            // 推送末影腰包数据更新
            EnderPocketBauble.pushEnderPocketDataToClient((ServerPlayer) player);
        }
    }

    @SubscribeEvent
    public static void onMaidToItem(MaidAndItemTransformEvent.ToItem event) {
        MaidOriginData.writeTransportData(event.getMaid(), event.getData());
    }

    @SubscribeEvent
    public static void onItemToMaid(MaidAndItemTransformEvent.ToMaid event) {
        MaidOriginData.readTransportData(event.getMaid(), event.getData());
    }


    @SubscribeEvent
    public static void onServerStart(ServerAboutToStartEvent event) {
        EnderPocketService.clearRemoteSessions(event.getServer());
        clearRuntimeSpellState();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        AllianceManager.cleanupLegacyTeams(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        EnderPocketService.clearRemoteSessions(event.getServer());
        clearRuntimeSpellState();
    }

    private static void clearRuntimeSpellState() {
        clearBaubleRuntimeState();
        Global.clearMaidRegistry();
        MaidHardRemovalProtection.clear();
        AnchorCoreBauble.clearRuntimeCache();
        SpellBookManager.clearAll();
        MaidSuppressionZone.clear();
        FriendlyDamageHealthGuard.clear();
    }

    private static void cleanupMaidBaubleRuntimeState(UUID maidId) {
        SoulBookBauble.cleanupMaid(maidId);
        WoundRimeBladeBauble.cleanupMaid(maidId);
        SilverCercisBauble.cleanupMaid(maidId);
        DreamCatCrystalBauble.cleanupMaid(maidId);
        SpringBloomReturnBauble.cleanupMaid(maidId);
        DreamCrystalMaidEvents.cleanupMaid(maidId);
    }

    private static void clearBaubleRuntimeState() {
        SoulBookBauble.clearSession();
        WoundRimeBladeBauble.clearSession();
        SilverCercisBauble.clearSession();
        SpringBloomReturnBauble.clearSession();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        EnderPocketService.tickRemoteSessions(event.getServer());
        MaidHardRemovalProtection.tick(event.getServer());
        SpellBookManager.tickPendingRemovals(event.getServer());
        AnchorCoreBauble.validateActiveTickets(event.getServer());
    }

    /**
     * 玩家登录时临时加载其锚定女仆所在区块，让女仆 tick 起来由锚定核心接手强加载。
     * 记录只由锚定核心维护（换区块时覆盖，卸下或失效时删除），这里只读不删。
     */
    private static void restorePlayerMaidChunkLoading(ServerPlayer player) {
        try {
            var savedPositions = player.getData(ChunkLoadingData.ATTACHMENT_TYPE).maidChunks();
            if (savedPositions.isEmpty()) {
                return;
            }

            int restoredCount = 0;
            for (var entry : savedPositions.entrySet()) {
                var info = entry.getValue();
                ServerLevel targetLevel = player.level().getServer().getLevel(info.levelKey());
                if (targetLevel == null) {
                    LOGGER.warn("无法找到维度 {} 来恢复女仆 {} 的区块加载", info.levelKey().identifier(), entry.getKey());
                    continue;
                }
                AnchorCoreBauble.addTemporaryTicket(targetLevel, new ChunkPos(info.chunkX(), info.chunkZ()));
                restoredCount++;
            }

            LOGGER.info("为玩家 {} 恢复了 {}/{} 个女仆的区块加载",
                player.getName().getString(), restoredCount, savedPositions.size());
        } catch (Exception e) {
            LOGGER.error("为玩家 {} 恢复女仆区块加载时发生严重错误", player.getName().getString(), e);
        }
    }
}
