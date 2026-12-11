package com.github.yimeng261.maidspell.stagewright.support;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.inventory.container.backpack.BaubleContainer;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.StacksResourceHandler;

import java.util.UUID;

/** 女仆生命周期与饰品槽的工具：致死、穿脱饰品、存取、按 UUID 找回。 */
public final class Maids {
    private Maids() {
    }

    /**
     * 清掉效果与伤害吸收。梦云水晶定时发的随机正面效果里有挡下整次伤害、抵掉伤害和改生命上限的，
     * 抽没抽到、抽到哪个都不固定，出手或量生命上限前先清掉。
     */
    public static void clearEffects(EntityMaid maid) {
        maid.removeAllEffects();
        maid.setAbsorptionAmount(0);
    }

    /** 先把生命压到 0.5，再施加绕过原版无敌的大伤害；饰品免疫或复活仍会生效。 */
    public static void kill(EntityMaid maid) {
        Actors.setMaidHealth(maid, 0.5F);
        maid.invulnerableTime = 0;
        maid.hurtServer((ServerLevel) maid.level(), maid.damageSources().genericKill(), 1000);
    }

    /** 清空所有饰品槽（与玩家在饰品栏拿走饰品一样触发卸下）。 */
    public static void takeOffAll(EntityMaid maid) {
        for (int slot = 0; slot < maid.getMaidBauble().size(); slot++) {
            takeOff(maid, slot);
        }
    }

    /** 使用饰品栏槽的实际回调取下物品。 */
    public static ItemStack takeOff(EntityMaid maid, int index) {
        var slot = BaubleContainer.BaubleSlot.create(maid, index, 0, 0);
        ItemStack removed = slot.remove(slot.getItem().getCount());
        slot.onShiftTakeoff(null, removed);
        return removed;
    }

    public static ItemStack putOn(EntityMaid maid, int index, ItemStack stack) {
        if (!bauble(maid, index).isEmpty()) takeOff(maid, index);
        BaubleContainer.BaubleSlot.create(maid, index, 0, 0).setByPlayer(stack);
        return bauble(maid, index);
    }

    /**
     * 饰品槽里女仆实际持有的那份物品。饰品把运行态写在这份物品的组件上，
     * 而物品处理器的公开读取只给副本，所以直接取它内部的列表。
     */
    public static ItemStack bauble(EntityMaid maid, int index) {
        NonNullList<ItemStack> stacks = Reflect.field(maid.getMaidBauble(), StacksResourceHandler.class, "stacks");
        return stacks.get(index);
    }

    /** 依次放进饰品槽 0、1、2……，返回女仆身上实际的那几份物品。 */
    public static ItemStack[] equip(EntityMaid maid, String... ids) {
        ItemStack[] stacks = new ItemStack[ids.length];
        for (int slot = 0; slot < ids.length; slot++) {
            putOn(maid, slot, Actors.stack(ids[slot]));
            stacks[slot] = bauble(maid, slot);
        }
        return stacks;
    }

    /** 当前关卡里按 UUID 找实体（魂符放出、读档后是新的实体对象）。 */
    public static Entity find(ServerLevel level, UUID uuid) {
        return level.getEntity(uuid);
    }

    /** 经原版 EntityStorage 写入独立的测试区块存档，再按区块卸载移除并重建实体。 */
    public static Entity reload(Stage ctx, Entity entity, int delay) {
        ServerLevel level = ctx.get(() -> (ServerLevel) entity.level());
        java.util.concurrent.CompletableFuture<java.util.Optional<net.minecraft.nbt.CompoundTag>> saved;
        try {
            var path = java.nio.file.Files.createTempDirectory("tlms-entity-reload-");
            var region = new net.minecraft.world.level.chunk.storage.SimpleRegionStorage(
                    new net.minecraft.world.level.chunk.storage.RegionStorageInfo("stagewright", level.dimension(), "entities"),
                    path, level.getServer().getFixerUpper(), false, net.minecraft.util.datafix.DataFixTypes.ENTITY_CHUNK);
            var storage = new net.minecraft.world.level.chunk.storage.EntityStorage(region, level, Runnable::run);
            ctx.cleanup(() -> {
                try {
                    storage.close();
                    try (var files = java.nio.file.Files.walk(path)) {
                        for (var file : files.sorted(java.util.Comparator.reverseOrder()).toList())
                            java.nio.file.Files.deleteIfExists(file);
                    }
                } catch (java.io.IOException e) {
                    throw new IllegalStateException("无法清理实体测试存档", e);
                }
            });
            saved = ctx.get(() -> {
                storage.storeEntities(new net.minecraft.world.level.entity.ChunkEntities<>(entity.chunkPosition(), java.util.List.of(entity)));
                var read = region.read(entity.chunkPosition());
                // 测试引擎的帧不在锚定核心的可信调用者白名单里，按可信的硬移除执行，否则锚定女仆留在世界里、读回的副本因 UUID 重复加不进去
                com.github.yimeng261.maidspell.utils.MaidHardRemovalProtection.runAllowingHardRemoval(
                        () -> entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
                return read;
            });
        } catch (java.io.IOException e) {
            throw new IllegalStateException("无法创建实体测试存档", e);
        }
        ctx.ticks(delay);
        ctx.await(40, "区块存档写完", saved::isDone);
        return ctx.get(() -> {
            var entries = saved.join().orElseThrow().getListOrEmpty("Entities");
            if (entries.size() != 1) {
                throw ctx.fail("区块存档实体数应为 1，实际为 " + entries.size());
            }
            Entity loaded = EntityType.loadEntityRecursive(entries.getCompoundOrEmpty(0), level, EntitySpawnReason.LOAD, e -> e);
            if (loaded == null) {
                throw ctx.fail("无法按区块存档数据重建实体");
            }
            if (!level.addFreshEntity(loaded)) {
                throw ctx.fail("读回的实体加不进世界：同 UUID 的原实体还在");
            }
            ctx.cleanup(() -> Actors.cleanupEntity(loaded));
            return loaded;
        });
    }

    /** 按原版实体转移流程复制到另一维度，保留 UUID、背包和饰品组件。 */
    public static Entity copyToDimension(Stage ctx, Entity entity, ServerLevel destination,
                                         net.minecraft.world.phys.Vec3 position) {
        Entity copied = entity.getType().create(destination, EntitySpawnReason.DIMENSION_TRAVEL);
        if (copied == null) throw new IllegalStateException("无法在目标维度创建实体");
        copied.restoreFrom(entity);
        copied.snapTo(position.x, position.y, position.z, entity.getYRot(), entity.getXRot());
        entity.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        destination.addDuringTeleport(copied);
        ctx.cleanup(() -> Actors.cleanupEntity(copied));
        return copied;
    }
}
