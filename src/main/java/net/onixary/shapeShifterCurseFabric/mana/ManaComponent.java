package net.onixary.shapeShifterCurseFabric.mana;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.util.ClientUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.sync.PlayerSyncPredicate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

// 试试这个实验性接口 省的我缓存ModifierList了
// 所有的公开Field尽量使用Class里的Method修改 直接修改Field可能会导致一些奇怪的同步Bug
public class ManaComponent implements AutoSyncedComponent {

    // 更新等级介绍 此更新指的是根据其他变量重新赋值 会清空之前的修改:

    // 仅初始化更新 -> 在ManaComponent初始化时更新一次 之后逻辑上不会修改 同步时不传输
    // 常更新 平均每tick都更新 -> 如果是Object类型尽量不要修改(改了也会刷新) 看具体Field区分是否同步时传输
    // 仅切换ManaTypeID时更新 -> 切换ManaTypeID时更新 加载时不会更新 一般是持久化存储 同步时不传输
    // 不会更新 -> 持久化存储 不会更新 同步时不传输
    // 同步时更新 -> 不会持久化存储 在触发同步时更新 看具体Field区分是否同步时传输

    // 仅客户端 同步时更新
    public static ResourceLocation LocalManaTypeID = null;  // 仅客户端 怎么想都不会出现在服务器端上 虽然服务器上的数据也会更新 我懒得给readFromNbt写客户端判断了 同步时更新

    public final @NotNull Player player;
    public final boolean isClient;
    // 双端 常更新
    private double ManaBeforeRegen = 0.0d;
    // 双端 常更新
    public double Mana = 0.0d;
    // 双端 常更新
    public @Nullable ResourceLocation ManaTypeID = null;
    // 双端 常更新
    public @NotNull HashMap<ResourceLocation, List<ResourceLocation>> ManaTypeSourceMap = new HashMap<>();
    // 仅服务器端 仅切换ManaTypeID时更新
    public @NotNull ManaUtils.ModifierList MaxManaModifier = new ManaUtils.ModifierList();
    // 仅服务器端 不会更新
    public @NotNull ManaUtils.ModifierList MaxManaModifierPlayerSide = new ManaUtils.ModifierList();
    // 双端 常更新 客户端->获取对应值 服务器端->获取对应值缓存
    public double MaxManaClient = 0.0d;
    // 仅服务器端 仅切换ManaTypeID时更新
    public @NotNull ManaUtils.ModifierList ManaRegenModifier = new ManaUtils.ModifierList();
    // 仅服务器端 不会更新
    public @NotNull ManaUtils.ModifierList ManaRegenModifierPlayerSide = new ManaUtils.ModifierList();
    // 双端 常更新 客户端->获取对应值 服务器端->获取对应值缓存
    public double ManaRegenClient = 0.0d;
    // 仅服务器端 常更新 客户端没用
    public boolean Dirty = false;
    // 双端 常更新
    public double tempRegen = 0.0d;
    // 双端 常更新
    public int tempRegenTime = 0;

    // 双端 同步时更新
    public @NotNull ManaHandler manaHandler = ManaRegistries.EMPTY_MANA_HANDLER;
    // 双端 不会更新 这个Field应该仅ManaComponent内部调用
    private boolean ManaHandler_IsManaFull = false;
    // 双端 不会更新 这个Field应该仅ManaComponent内部调用
    private boolean ManaHandler_IsManaEmpty = false;

    public ManaComponent() {
        ShapeShifterCurseFabric.LOGGER.error("ManaComponent: You should not create a ManaComponent without a player entity!");
        this.player = null;
        this.isClient = false;
    }

    public ManaComponent(Player player) {
        this.player = Objects.requireNonNull(player);
        this.isClient = this.player.level().isClientSide;
    }

    public boolean isNeedSync() {
        return this.Dirty || this.MaxManaModifier.needSync || this.ManaRegenModifier.needSync;
    }

    public boolean isEnabled() {
        return ManaTypeID != null;
    }

    public @Nullable ResourceLocation getManaTypeID() {
        return ManaTypeID;
    }

    // 防止出现先加后减的情况

    public void gainManaTypeID(@NotNull ResourceLocation manaTypeID, @NotNull ResourceLocation manaSourceID) {
        if (!ManaTypeSourceMap.computeIfAbsent(manaTypeID, k -> new ArrayList<>()).contains(manaSourceID)) {
            ManaTypeSourceMap.get(manaTypeID).add(manaSourceID);
        }
        this.__setManaTypeID__(manaTypeID);
    }

    public void loseManaTypeID(@NotNull ResourceLocation manaTypeID, @NotNull ResourceLocation manaSourceID) {
        if (ManaTypeSourceMap.computeIfAbsent(manaTypeID, k -> new ArrayList<>()).contains(manaSourceID)) {
            ManaTypeSourceMap.get(manaTypeID).remove(manaSourceID);
        }
        if (ManaTypeSourceMap.get(manaTypeID).isEmpty()) {
            ManaTypeSourceMap.remove(manaTypeID);
        }
        // 从Map里加载一个
        for (ResourceLocation id : ManaTypeSourceMap.keySet()) {
            if (!ManaTypeSourceMap.get(id).isEmpty()) {
                this.__setManaTypeID__(id);
                return;
            } else {
                ManaTypeSourceMap.remove(id);
            }
        }
        this.__setManaTypeID__(null);
    }

    public void setManaTypeID(@Nullable ResourceLocation manaTypeID) {
        ManaTypeSourceMap.clear();
        this.__setManaTypeID__(manaTypeID);
    }

    public boolean isManaTypeExists(@NotNull ResourceLocation manaTypeID, @Nullable ResourceLocation source) {
        if (ManaTypeSourceMap.containsKey(manaTypeID)) {
            if (source == null) {
                return true;
            } else {
                return ManaTypeSourceMap.get(manaTypeID).contains(source);
            }
        }
        return false;
    }

    private void __reloadManaHandler__(@Nullable ResourceLocation manaTypeID) {
        this.manaHandler = ManaRegistries.getManaHandlerOrDefault(manaTypeID);
    }

    private void __setManaTypeID__(@Nullable ResourceLocation manaTypeID) {
        if (Objects.equals(this.ManaTypeID, manaTypeID)) {
            return;
        }
        this.ManaTypeID = manaTypeID;
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT && this.player == ClientUtils.getPlayer()) {
            LocalManaTypeID = this.ManaTypeID;
        }
        this.MaxManaModifier.clear();
        this.ManaRegenModifier.clear();
        this.MaxManaModifier = ManaRegistries.getMaxManaModifier(manaTypeID);
        this.ManaRegenModifier = ManaRegistries.getManaRegenModifier(manaTypeID);
        this.__reloadManaHandler__(manaTypeID);
        this.onCommonManaBarChange();
        this.Dirty = true;
    }

    public double getMaxMana() {
        if (this.player.level().isClientSide) {
            return MaxManaClient;
        }
        return MaxManaModifier.apply(this.player, 0.0d, this.MaxManaModifierPlayerSide);
    }

    public double getManaRegen() {
        if (this.player.level().isClientSide) {
            return ManaRegenClient;
        }
        return ManaRegenModifier.apply(this.player, 0.0d, this.ManaRegenModifierPlayerSide);
    }

    public double getMana() {
        return Mana;
    }

    public double setMana(double mana) {
        this.__SetMana__(mana);
        this.Dirty = true;
        return this.Mana;
    }

    public double gainMana(double mana) {
        this.__SetMana__(this.Mana + mana);
        this.Dirty = true;
        return this.Mana;
    }

    public double consumeMana(double mana) {
        this.__SetMana__(this.Mana - mana);
        this.Dirty = true;
        return this.Mana;
    }

    public void gainManaWithTime(double mana, int time) {
        this.mergeTempRegen(mana, time);
        this.Dirty = true;
    }

    public boolean isManaAbove(double mana) {
        return this.Mana >= mana;
    }

    private void mergeTempRegen(double newTempRegen, int newTempRegenTime) {
        double remainingRegen = this.tempRegenTime * this.tempRegen;
        double totalRegen = remainingRegen + newTempRegen * newTempRegenTime;
        int maxTime = Math.max(this.tempRegenTime, newTempRegenTime);
        // 除0问题
        if (maxTime == 0) {
            this.tempRegen = 0.0d;
            this.tempRegenTime = 0;
            return;
        }
        this.tempRegen = totalRegen / maxTime;
        if (this.tempRegen == 0.0d) {
            this.tempRegenTime = 0;
        } else {
            this.tempRegenTime = maxTime;
        }
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer otherPlayer) {
        return PlayerSyncPredicate.only(this.player).shouldSyncWith(otherPlayer);
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag nbtCompound, HolderLookup.@NotNull Provider registryLookup) {
        this.readFromNbt(nbtCompound, true, registryLookup);
    }

    public void readFromNbt(CompoundTag nbtCompound, Boolean SaveMode, HolderLookup.Provider registryLookup) {
        ManaBeforeRegen = nbtCompound.getDouble("ManaBeforeRegen");
        Mana = nbtCompound.getDouble("Mana");
        this.checkManaHook();
        if (nbtCompound.contains("ManaTypeID")) {
            // this.__setManaTypeID__(Identifier.tryParse(nbtCompound.getString("ManaTypeID")));
            this.ManaTypeID = ResourceLocation.tryParse(nbtCompound.getString("ManaTypeID"));
        } else {
            // this.__setManaTypeID__(null);
            this.ManaTypeID = null;
        }
        this.__reloadManaHandler__(this.ManaTypeID);
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT && this.player == ClientUtils.getPlayer()) {
            LocalManaTypeID = this.ManaTypeID;
        }
        MaxManaClient = nbtCompound.getDouble("MaxMana");
        ManaRegenClient = nbtCompound.getDouble("ManaRegen");
        tempRegen = nbtCompound.getDouble("tempRegen");
        tempRegenTime = nbtCompound.getInt("tempRegenTime");
        if (SaveMode) {
            if (nbtCompound.contains("MaxManaModifier")) {
                CompoundTag maxManaCompound = nbtCompound.getCompound("MaxManaModifier");
                this.MaxManaModifier.readFromNbt(maxManaCompound);
            }
            if (nbtCompound.contains("MaxManaModifierPlayerSide")) {
                CompoundTag maxManaPlayerSideCompound = nbtCompound.getCompound("MaxManaModifierPlayerSide");
                this.MaxManaModifierPlayerSide.readFromNbt(maxManaPlayerSideCompound);
            }
            if (nbtCompound.contains("ManaRegenModifier")) {
                CompoundTag manaRegenCompound = nbtCompound.getCompound("ManaRegenModifier");
                this.ManaRegenModifier.readFromNbt(manaRegenCompound);
            }
            if (nbtCompound.contains("ManaRegenModifierPlayerSide")) {
                CompoundTag manaRegenPlayerSideCompound = nbtCompound.getCompound("ManaRegenModifierPlayerSide");
                this.ManaRegenModifierPlayerSide.readFromNbt(manaRegenPlayerSideCompound);
            }
            if (nbtCompound.contains("ManaTypeSourceMap")) {
                ManaTypeSourceMap.clear();
                CompoundTag manaTypeMap = nbtCompound.getCompound("ManaTypeSourceMap");
                for (String manaTypeID : manaTypeMap.getAllKeys()) {
                    ListTag manaTypeSourceID = manaTypeMap.getList(manaTypeID, Tag.TAG_STRING);
                    ManaTypeSourceMap.computeIfAbsent(ResourceLocation.tryParse(manaTypeID), k -> new ArrayList<>()).addAll(manaTypeSourceID.stream().map(Tag::getAsString).map(ResourceLocation::tryParse).toList());
                }
            }
        }
        this.Dirty = true;
    }

    public void clear() {
        this.ManaTypeID = null;
        this.__reloadManaHandler__(null);
        this.ManaBeforeRegen = 0.0d;
        this.Mana = 0.0d;
        this.MaxManaClient = 0.0d;
        this.ManaRegenClient = 0.0d;
        this.tempRegen = 0.0d;
        this.tempRegenTime = 0;
        this.ManaTypeSourceMap.clear();
        this.MaxManaModifier.clear();
        this.MaxManaModifierPlayerSide.clear();
        this.ManaRegenModifier.clear();
        this.ManaRegenModifierPlayerSide.clear();
        this.Dirty = true;
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag nbtCompound, HolderLookup.@NotNull Provider registryLookup) {
        this.writeToNbt(nbtCompound, true, registryLookup);
    }

    public void writeToNbt(CompoundTag nbtCompound, Boolean SaveMode, HolderLookup.Provider registryLookup) {
        nbtCompound.putDouble("ManaBeforeRegen", this.ManaBeforeRegen);
        nbtCompound.putDouble("Mana", Mana);
        if (this.ManaTypeID != null) {
            nbtCompound.putString("ManaTypeID", this.ManaTypeID.toString());
        }
        this.Dirty = false;
        nbtCompound.putDouble("MaxMana", MaxManaClient);
        this.MaxManaModifier.needSync = false;
        nbtCompound.putDouble("ManaRegen", ManaRegenClient);
        this.ManaRegenModifier.needSync = false;
        nbtCompound.putDouble("tempRegen", tempRegen);
        nbtCompound.putInt("tempRegenTime", tempRegenTime);
        if (SaveMode) {
            CompoundTag maxManaCompound = new CompoundTag();
            this.MaxManaModifier.writeToNbt(maxManaCompound);
            nbtCompound.put("MaxManaModifier", maxManaCompound);
            CompoundTag maxManaPlayerSideCompound = new CompoundTag();
            this.MaxManaModifierPlayerSide.writeToNbt(maxManaPlayerSideCompound);
            nbtCompound.put("MaxManaModifierPlayerSide", maxManaPlayerSideCompound);
            CompoundTag manaRegenCompound = new CompoundTag();
            this.ManaRegenModifier.writeToNbt(manaRegenCompound);
            nbtCompound.put("ManaRegenModifier", manaRegenCompound);
            CompoundTag manaRegenPlayerSideCompound = new CompoundTag();
            this.ManaRegenModifierPlayerSide.writeToNbt(manaRegenPlayerSideCompound);
            nbtCompound.put("ManaRegenModifierPlayerSide", manaRegenPlayerSideCompound);
            CompoundTag manaTypeMap = new CompoundTag();
            for (ResourceLocation manaType : this.ManaTypeSourceMap.keySet()) {
                ListTag manaTypeSourceID = new ListTag();
                manaTypeSourceID.addAll(this.ManaTypeSourceMap.get(manaType).stream().map(identifier -> StringTag.valueOf(identifier.toString())).toList());
                manaTypeMap.put(manaType.toString(), manaTypeSourceID);
            }
            nbtCompound.put("ManaTypeSourceMap", manaTypeMap);
        }
    }

    @Override
    public void writeSyncPacket(RegistryFriendlyByteBuf buf, ServerPlayer recipient) {
        CompoundTag tag = new CompoundTag();
        this.writeToNbt(tag, false, buf.registryAccess());
        buf.writeNbt(tag);
    }

    @Override
    public void applySyncPacket(RegistryFriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        if (tag != null) {
            this.readFromNbt(tag, false, buf.registryAccess());
        }

    }

    public boolean shouldCopyForRespawn(boolean lossless, boolean keepInventory, boolean sameCharacter) {
        return true;
    }

    public void copyForRespawn(ManaComponent original, boolean lossless, boolean keepInventory, boolean sameCharacter) {
        this.copyFrom(original);
    }

    public void copyFrom(ManaComponent other) {
        this.Mana = other.Mana;
        this.ManaTypeID = other.ManaTypeID;
        this.__reloadManaHandler__(this.ManaTypeID);
        this.ManaTypeSourceMap = other.ManaTypeSourceMap;
        this.MaxManaModifier = other.MaxManaModifier;
        this.MaxManaModifierPlayerSide = other.MaxManaModifierPlayerSide;
        this.MaxManaClient = other.MaxManaClient;
        this.ManaRegenModifier = other.ManaRegenModifier;
        this.ManaRegenModifierPlayerSide = other.ManaRegenModifierPlayerSide;
        this.ManaRegenClient = other.ManaRegenClient;
        this.tempRegen = other.tempRegen;
        this.tempRegenTime = other.tempRegenTime;
        this.Dirty = other.Dirty;
    }

    private void __SetMana__(double mana) {
        this.Mana = Math.max(Math.min(mana, this.getMaxMana()), 0.0d);
        this.onCommonManaChange();
    }

    private void regenMana() {
        this.ManaBeforeRegen = this.Mana;
        this.__SetMana__(this.Mana + this.getManaRegen() + this.tempRegen);
    }

    public void tick() {
        // 更新属性
        this.MaxManaClient = this.getMaxMana();
        this.ManaRegenClient = this.getManaRegen();
        // 每Tick调用一次 onCommonTick 如果有其他钩子可以使用MixinInterface解决
        this.onCommonTick();
        // 回复魔力逻辑
        this.regenMana();  // 除发魔力变更 就算为0也会触发
        if (this.tempRegen != 0) {
            this.tempRegenTime--;
            if (this.tempRegenTime <= 0) {
                this.tempRegen = 0;
                this.tempRegenTime = 0;
                this.Dirty = true;
            }
        }
    }

    public void onCommonManaBarChange() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        if (this.isClient) {
            this.onClientManaBarChange(this.player);
        } else {
            this.onServerManaBarChange(this.player);
        }
    }

    public void onClientManaBarChange(Player clientPlayerEntity) {
        manaHandler.getOnClientInit().accept(this, clientPlayerEntity);
    }

    public void onServerManaBarChange(Player serverPlayerEntity) {
        manaHandler.getOnServerInit().accept(this, serverPlayerEntity);
    }

    public void onCommonManaChange() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        if (this.isClient) {
            this.onClientManaChange(this.player);
        } else {
            this.onServerManaChange(this.player);
        }
        this.checkManaHook();
    }

    public void checkManaHook() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        double CheckManaMax = Math.max(this.Mana, this.ManaBeforeRegen);
        if (CheckManaMax >= this.MaxManaClient) {
            if (!this.ManaHandler_IsManaFull) {
                this.ManaHandler_IsManaFull = true;
                this.onCommonManaFull();
            }
        } else {
            this.ManaHandler_IsManaFull = false;
        }
        double CheckManaMin = Math.min(this.Mana, this.ManaBeforeRegen);
        if (CheckManaMin <= 0) {
            if (!this.ManaHandler_IsManaEmpty) {
                this.ManaHandler_IsManaEmpty = true;
                this.onCommonManaEmpty();
            }
        } else {
            this.ManaHandler_IsManaEmpty = false;
        }
    }

    public void onServerManaChange(Player serverPlayerEntity) {
        manaHandler.getOnServerManaChange().accept(this, serverPlayerEntity);
    }

    public void onClientManaChange(Player clientPlayerEntity) {
        manaHandler.getOnClientManaChange().accept(this, clientPlayerEntity);
    }

    public void onCommonTick() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        if (this.isClient) {
            this.onClientTick(this.player);
        } else {
            this.onServerTick(this.player);
        }
    }

    public void onServerTick(Player serverPlayerEntity) {
        manaHandler.getOnServerManaTick().accept(this, serverPlayerEntity);
    }

    public void onClientTick(Player clientPlayerEntity) {
        manaHandler.getOnClientManaTick().accept(this, clientPlayerEntity);
    }

    public void onCommonManaFull() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        if (this.isClient) {
            this.onClientManaFull(this.player);
        } else {
            this.onServerManaFull(this.player);
        }
    }

    public void onServerManaFull(Player serverPlayerEntity) {
        manaHandler.getOnServerManaFull().accept(this, serverPlayerEntity);
    }

    public void onClientManaFull(Player clientPlayerEntity) {
        manaHandler.getOnClientManaFull().accept(this, clientPlayerEntity);
    }

    public void onCommonManaEmpty() {
        if (this.manaHandler == ManaRegistries.EMPTY_MANA_HANDLER) return;
        if (this.isClient) {
            this.onClientManaEmpty(this.player);
        } else {
            this.onServerManaEmpty(this.player);
        }
    }

    public void onServerManaEmpty(Player serverPlayerEntity) {
        manaHandler.getOnServerManaEmpty().accept(this, serverPlayerEntity);
    }

    public void onClientManaEmpty(Player clientPlayerEntity) {
        manaHandler.getOnClientManaEmpty().accept(this, clientPlayerEntity);
    }
}
