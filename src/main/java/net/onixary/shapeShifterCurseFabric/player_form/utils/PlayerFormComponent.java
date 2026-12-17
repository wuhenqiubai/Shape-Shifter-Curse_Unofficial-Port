package net.onixary.shapeShifterCurseFabric.player_form.utils;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.perk.RegPerks;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.util.InitialFormUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;

import java.util.*;


public class PlayerFormComponent implements AutoSyncedComponent {
    public static final ComponentKey<PlayerFormComponent> COMPONENT = ComponentRegistry.getOrCreate(ShapeShifterCurseFabric.identifier("player_form"), PlayerFormComponent.class);

    // form的2个值禁止使用非setForm函数修改 除非你知道你在干什么 读取可以直接读 但是修改请使用setForm
    public @NotNull IForm nowForm = RegPlayerForms.ORIGINAL_BEFORE_ENABLE;
    public @Nullable ResourceLocation nowFormID = nowForm.getFormID();
    public @NotNull ResourceLocation fallbackFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
    public final List<IForm> formHistory = new ArrayList<>();
    public boolean seenDeerResonance;
    // 诅咒之月逻辑
    public boolean isCursedMoonApplied = false;
    public boolean lastTransformByCure = false;  // 仅用于诅咒之月 进入和退出诅咒之月时会清空
    public @Nullable IForm BeforeCursedMoonAppliedForm = null;
    public @Nullable IForm AfterCursedMoonAppliedForm = null;
    // 变形系统
    public @Nullable IForm transformTargetForm = null;
    // CTP系统
    public ResourceLocation customPotionFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
    // 本能系统
    public float instinctValue = 0.0f;
    public float instinctRate = 0.0f;
    public HashMap<ResourceLocation, InstinctUtils.InstinctEffect> instinctEffects = new HashMap<>();

    public ResourceLocation nowPerkTree = RegPerks.EMPTY_PERK_TREE;
    public HashMap<ResourceLocation, List<ResourceLocation>> formPerkMap = new HashMap<>();
    // TODO 之后改成玩家全局的吧 这样写感觉不太行
    public final Set<ResourceLocation> freePerkForms = new HashSet<>();

    // 仅用于(客户端)和(服务器端判断是否需要同步)
    public boolean isFlying;

    // 临时变量
    public Player player = null;

    public PlayerFormComponent(Player player) {
        this.player = player;
        this.nowForm = InitialFormUtils.getInitialForm(player);
        this.nowFormID = nowForm.getFormID();
        this.fallbackFormID = nowForm.getFormID();
        this.isFlying = false;
    }

    public @NotNull IForm getFallbackForm() {
        IForm form = RegPlayerForms.getPlayerForm(this.fallbackFormID);
        if (form == null) {
            return InitialFormUtils.getInitialForm(player);
        }
        return form;
    }

    public void setFallbackForm(@Nullable ResourceLocation formID) {
        IForm form = RegPlayerForms.getPlayerForm(formID);
        if (form == null) {
            ShapeShifterCurseFabric.LOGGER.warn("Fallback form not found");
            formID = InitialFormUtils.getInitialForm(player).getFormID();
        } else if (form.isDynamicForm()) {
            ShapeShifterCurseFabric.LOGGER.warn("Fallback form not supported dynamic form");
            formID = InitialFormUtils.getInitialForm(player).getFormID();
        } else if (form instanceof NeedCheckUsableForm) {
            ShapeShifterCurseFabric.LOGGER.warn("Fallback form not supported need check usable form");
            formID = InitialFormUtils.getInitialForm(player).getFormID();
        }
        this.fallbackFormID = formID;
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        seenDeerResonance = tag.getBoolean("seenDeerResonance");
        freePerkForms.clear();
        for (Tag entry : tag.getList("free_perk_forms", Tag.TAG_STRING)) {
            ResourceLocation form = ResourceLocation.tryParse(entry.getAsString());
            if (form != null) freePerkForms.add(form);
        }
        if (tag.contains("no_form_id") && tag.getBoolean("no_form_id")) {
            nowFormID = null;
            nowForm = RegPlayerForms.ORIGINAL_BEFORE_ENABLE;
        } else {
            if (tag.contains("nowFormID")) {
                nowFormID = ResourceLocation.tryParse(tag.getString("nowFormID"));
                nowForm = FormUtils.parseForm(nowFormID, RegPlayerForms.ORIGINAL_BEFORE_ENABLE);
            } else {
                nowFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
                nowForm = RegPlayerForms.ORIGINAL_BEFORE_ENABLE;
            }
        }
        if (tag.contains("fallbackFormID")) {
            ResourceLocation fallbackFormIDNullable = ResourceLocation.tryParse(tag.getString("fallbackFormID"));
            fallbackFormID = fallbackFormIDNullable == null ? RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID() : fallbackFormIDNullable;
        }
        // 旧版兼容补丁 只迁移形态数据 其他全Drop了
        if (tag.contains("currentForm")) {
            nowFormID = ResourceLocation.tryParse(tag.getString("currentForm"));
            nowForm = FormUtils.parseForm(nowFormID, RegPlayerForms.ORIGINAL_BEFORE_ENABLE);
        }
        if (tag.contains("formHistory")) {
            formHistory.clear();
            ListTag history = tag.getList("formHistory", Tag.TAG_STRING);
            formHistory.clear();
            for (Tag element : history) {
                IForm form = FormUtils.parseForm(ResourceLocation.tryParse(element.getAsString()), null);
                if (form != null) {
                    formHistory.add(form);
                }
            }
        }
        if (tag.contains("isCursedMoonApplied")) {
            isCursedMoonApplied = tag.getBoolean("isCursedMoonApplied");
        } else {
            isCursedMoonApplied = false;
        }
        if (tag.contains("lastTransformByCure")) {
            lastTransformByCure = tag.getBoolean("lastTransformByCure");
        } else {
            lastTransformByCure = false;
        }
        if (tag.contains("BeforeCursedMoonAppliedForm")) {
            BeforeCursedMoonAppliedForm = FormUtils.parseForm(ResourceLocation.tryParse(tag.getString("BeforeCursedMoonAppliedForm")), null);
        } else {
            BeforeCursedMoonAppliedForm = null;
        }
        if (tag.contains("AfterCursedMoonAppliedForm")) {
            AfterCursedMoonAppliedForm = FormUtils.parseForm(ResourceLocation.tryParse(tag.getString("AfterCursedMoonAppliedForm")), null);
        } else {
            AfterCursedMoonAppliedForm = null;
        }
        if (tag.contains("transformTargetForm")) {
            transformTargetForm = FormUtils.parseForm(ResourceLocation.tryParse(tag.getString("transformTargetForm")), null);
        } else {
            transformTargetForm = null;
        }
        if (tag.contains("customPotionFormID")) {
            customPotionFormID = ResourceLocation.tryParse(tag.getString("customPotionFormID"));
            if (customPotionFormID == null) {
                customPotionFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
            }
        } else {
            customPotionFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
        }
        if (tag.contains("instinctValue")) {
            instinctValue = tag.getFloat("instinctValue");
        } else {
            instinctValue = 0f;
        }
        if (tag.contains("instinctRate")) {
            instinctRate = tag.getFloat("instinctRate");
        } else {
            instinctRate = 0f;
        }
        if (tag.contains("instinctEffects")) {
            instinctEffects.clear();
            CompoundTag effects = tag.getCompound("instinctEffects");
            for (String key : effects.getAllKeys()) {
                instinctEffects.put(ResourceLocation.tryParse(key), InstinctUtils.InstinctEffect.fromNBT(effects.getCompound(key)));
            }
        }
        if (tag.contains("now_perk_tree")) {
            nowPerkTree = ResourceLocation.tryParse(tag.getString("now_perk_tree"));
            if (nowPerkTree == null) {
                nowPerkTree = RegPerks.EMPTY_PERK_TREE;
            }
        }
        if (tag.contains("perks")) {
            formPerkMap.clear();
            CompoundTag perks = tag.getCompound("perks");
            for (String key : perks.getAllKeys()) {
                ResourceLocation treeID = ResourceLocation.tryParse(key);
                if (treeID != null) {
                    List<ResourceLocation> perkList = new ArrayList<>();
                    ListTag perkListNBT = perks.getList(key, Tag.TAG_STRING);
                    for (Tag element : perkListNBT) {
                        ResourceLocation perkID = ResourceLocation.tryParse(element.getAsString());
                        if (perkID != null && !perkList.contains(perkID)) {
                            perkList.add(perkID);
                        }
                    }
                    formPerkMap.put(treeID, perkList);
                }
            }
        }
        if (player.level().isClientSide) {
            if (player.isLocalPlayer()) {
                InstinctUtils.fromInstinctUpdate(instinctValue, instinctRate);
            }
            if (tag.contains("isFlying")) {
                this.isFlying = tag.getBoolean("isFlying");
            }
        } else {
            this.isFlying = player.getAbilities().flying;
        }
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        CollectionTag freeForms = new ListTag();
        for (ResourceLocation form : freePerkForms) freeForms.add(StringTag.valueOf(form.toString()));
        tag.put("free_perk_forms", freeForms);
        if (nowFormID != null) {
            tag.putString("nowFormID", nowFormID.toString());
        } else {
            tag.putBoolean("no_form_id", true);
        }
        tag.putString("fallbackFormID", fallbackFormID.toString());
        ListTag history = new ListTag();
        for (IForm form : formHistory) {
            history.add(StringTag.valueOf(form.getFormID().toString()));
        }
        tag.put("formHistory", history);
        tag.putBoolean("seenDeerResonance", seenDeerResonance);
        tag.putBoolean("isCursedMoonApplied", isCursedMoonApplied);
        tag.putBoolean("lastTransformByCure", lastTransformByCure);
        if (BeforeCursedMoonAppliedForm != null) {
            tag.putString("BeforeCursedMoonAppliedForm", BeforeCursedMoonAppliedForm.getFormID().toString());
        }
        if (AfterCursedMoonAppliedForm != null) {
            tag.putString("AfterCursedMoonAppliedForm", AfterCursedMoonAppliedForm.getFormID().toString());
        }
        if (transformTargetForm != null) {
            tag.putString("transformTargetForm", transformTargetForm.getFormID().toString());
        }
        if (customPotionFormID != null) {
            tag.putString("customPotionFormID", customPotionFormID.toString());
        }
        tag.putFloat("instinctValue", instinctValue);
        tag.putFloat("instinctRate", instinctRate);
        CompoundTag effects = new CompoundTag();
        for (Map.Entry<ResourceLocation, InstinctUtils.InstinctEffect> entry : instinctEffects.entrySet()) {
            CompoundTag effect = new CompoundTag();
            entry.getValue().toNBT(effect);
            effects.put(entry.getKey().toString(), effect);
        }
        tag.put("instinctEffects", effects);
        tag.putString("now_perk_tree", nowPerkTree.toString());
        CompoundTag perks = new CompoundTag();
        for (Map.Entry<ResourceLocation, List<ResourceLocation>> perkEntry : formPerkMap.entrySet()) {
            ListTag perkTree = new ListTag();
            for (ResourceLocation perkID : perkEntry.getValue()) {
                perkTree.add(StringTag.valueOf(perkID.toString()));
            }
            if (perkTree.isEmpty()) {
                continue;
            }
            perks.put(perkEntry.getKey().toString(), perkTree);
        }
        tag.put("perks", perks);
        tag.putBoolean("isFlying", this.player.getAbilities() != null && this.player.getAbilities().flying);
    }

    public void clear() {
        freePerkForms.clear();
        this.nowForm = InitialFormUtils.getInitialForm(this.player);
        this.nowFormID = nowForm.getFormID();
        formHistory.clear();
        isCursedMoonApplied = false;
        lastTransformByCure = false;
        BeforeCursedMoonAppliedForm = null;
        AfterCursedMoonAppliedForm = null;
        transformTargetForm = null;
        customPotionFormID = RegPlayerForms.ORIGINAL_BEFORE_ENABLE.getFormID();
        instinctValue = 0.0f;
        instinctRate = 0.0f;
        instinctEffects.clear();
    }

    public void sync() {
        COMPONENT.sync(this.player);
    }

    public void setForm(IForm form) {
        nowForm = form;
        nowFormID = form.getFormID();
    }

    public void setForm(ResourceLocation formID) {
        nowForm = FormUtils.parseForm(formID, RegPlayerForms.ORIGINAL_BEFORE_ENABLE);
        nowFormID = formID;
    }

    public void checkFlyUpdate() {
        boolean isFlying = player.getAbilities().flying;
        if (isFlying != this.isFlying) {
            this.isFlying = isFlying;
            sync();
        }
    }
}
