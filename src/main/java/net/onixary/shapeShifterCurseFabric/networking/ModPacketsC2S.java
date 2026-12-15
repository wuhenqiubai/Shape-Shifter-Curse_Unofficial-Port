package net.onixary.shapeShifterCurseFabric.networking;

import io.github.apace100.apoli.component.PowerHolderComponent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.additional_power.*;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.perk.PerkUtils;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.IPlayerAnimController;
import net.onixary.shapeShifterCurseFabric.player_form.DynamicForm;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.ISubForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.skin.PlayerSkinComponent;
import net.onixary.shapeShifterCurseFabric.player_form.skin.RegPlayerSkinComponent;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.TransformManager;
import net.onixary.shapeShifterCurseFabric.util.FormTextureUtils;

import net.minecraft.world.InteractionHand;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.ITMob;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer.TransformativeDeerEntity;
import java.util.UUID;

import static net.onixary.shapeShifterCurseFabric.networking.ModPackets.*;

// 应仅在服务器端注册
// This class should only be registered on the server side
public class ModPacketsC2S {

    public static void registerClient() {
        BytePayload.registerC2S(VALIDATE_START_BOOK_BUTTON);
        BytePayload.registerC2S(ResourceLocation.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, "update_skin_setting"));
        BytePayload.registerC2S(JUMP_DETACH_REQUEST_ID);
        BytePayload.registerC2S(JUMP_EVENT_ID);
        BytePayload.registerC2S(SPRINTING_TO_SNEAKING_EVENT_ID);
        BytePayload.registerC2S(UPDATE_CUSTOM_SETTING);
        BytePayload.registerC2S(UPDATE_CUSTOM_COLOR);
        BytePayload.registerC2S(OLD_SET_PATRON_FORM);
        BytePayload.registerC2S(SET_FORM);
        BytePayload.registerC2S(UPDATE_POWER_ANIM_DATA_TO_SERVER);
        BytePayload.registerC2S(REQUEST_POWER_ANIM_DATA);
        BytePayload.registerC2S(ADD_PERK);
        BytePayload.registerC2S(REQUEST_PERK_AVAILABILITY);
        BytePayload.registerC2S(REQUEST_PERK_DATA);
        BytePayload.registerC2S(REQUEST_SET_SUB_FORM);
        BytePayload.registerC2S(ACCEPT_DEER_OFFER);
    }

    public static void register() {
	    registerClient();

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(ACCEPT_DEER_OFFER), (payload, ctx) -> {
            int id = payload.data().readVarInt();
            InteractionHand hand = payload.data().readEnum(InteractionHand.class);
            ctx.server().execute(() -> {
                if (ctx.player().level().getEntity(id) instanceof TransformativeDeerEntity deer && deer.canOffer(ctx.player(), hand)) {
                    ITMob.applyStatusByChance(deer.getStatusChance(), ctx.player(), deer.getStatusEffect());
                }
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(ModPackets.VALIDATE_START_BOOK_BUTTON),
                ModPacketsC2S::onPressStartBookButton);
        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(ResourceLocation.fromNamespaceAndPath(
                        ShapeShifterCurseFabric.MOD_ID, "update_skin_setting")),
                (payload, ctx) -> {
                    boolean keepOriginalSkin = payload.data().readBoolean();
                    ctx.server().execute(() -> {
                        PlayerSkinComponent skinComp = RegPlayerSkinComponent.SKIN_SETTINGS.get(ctx.player());
                        skinComp.setKeepOriginalSkin(keepOriginalSkin);
                        // 同步到所有客户端，包括发送者自己
                        RegPlayerSkinComponent.SKIN_SETTINGS.sync(ctx.player());
                    });
                }
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(JUMP_DETACH_REQUEST_ID), (payload, ctx) -> {
            ctx.server().execute(() -> {
                BatBlockAttachPower attachPower = PowerHolderComponent.getPowers(ctx.player(), BatBlockAttachPower.class)
                        .stream()
                        .filter(BatBlockAttachPower::isAttached)
                        .findFirst()
                        .orElse(null);

                if (attachPower != null) {
                    attachPower.handleJump(ctx.player());
                }
            });
        });

        // jump_event condition handle
        ServerPlayNetworking.registerGlobalReceiver(BytePayload.id(JUMP_EVENT_ID), (payload, ctx) -> ctx.server().execute(() -> {
            ctx.server().execute(() -> {
                // 在服务器端设置跳跃状态
                JumpEventCondition.setJumping(ctx.player(), true);
                PowerHolderComponent.getPowers(ctx.player(), ActionOnJumpPower.class).forEach(ActionOnJumpPower::executeAction);
                PowerHolderComponent.getPowers(ctx.player(), SneakingJumpClashPower.class).forEach(sneakingJumpClashPower -> sneakingJumpClashPower.jumpTicks = 5);
            });
        }));

        // SPRINTING_TO_SNEAKING_EVENT condition handle
        ServerPlayNetworking.registerGlobalReceiver(BytePayload.id(SPRINTING_TO_SNEAKING_EVENT_ID), (payload, ctx) -> ctx.server().execute(() -> {
            // 在服务器端处理疾跑转潜行事件
            PowerHolderComponent.getPowers(ctx.player(), ActionOnSprintingToSneakingPower.class).forEach(ActionOnSprintingToSneakingPower::executeAction);
        }));

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(UPDATE_CUSTOM_SETTING),
                ModPacketsC2S::onUpdatePlayerCustomConfig
        );


        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(UPDATE_CUSTOM_COLOR),
                ModPacketsC2S::onUpdatePlayerCustomColor
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(OLD_SET_PATRON_FORM),
                ModPacketsC2S::receiveSetPatronForm
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(SET_FORM),
                ModPacketsC2S::receiveSetForm
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(UPDATE_POWER_ANIM_DATA_TO_SERVER),
                ModPacketsC2S::onUpdatePowerAnimationData
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(REQUEST_POWER_ANIM_DATA),
                ModPacketsC2S::onRequestPowerAnimationData
        );
        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(ADD_PERK),
                ModPacketsC2S::receiveAddPerk
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(REQUEST_PERK_AVAILABILITY),
                ModPacketsC2S::receiveRequestPerkAvailability
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(REQUEST_PERK_DATA),
                ModPacketsC2S::receiveRequestPerkData
        );

        ServerPlayNetworking.registerGlobalReceiver(
                BytePayload.id(REQUEST_SET_SUB_FORM),
                ModPacketsC2S::receiveRequestSetSubForm
        );
    }

    private static void onPressStartBookButton(BytePayload payload, ServerPlayNetworking.Context ctx) {
        // 就凭这个网络Bug 我就可以做一个可以直接还原形态的作弊客户端 还可以给其他玩家还原 不知道为什么要往buf里写uuid
        // UUID playerUuid = packetByteBuf.readUuid();
        ctx.server().execute(() -> {
            // 通过 UUID 获取玩家实例
            // ServerPlayerEntity targetPlayer = minecraftServer.getPlayerManager().getPlayer(playerUuid);
            if (ctx.player() != null && RegPlayerForms.ORIGINAL_BEFORE_ENABLE.isPlayerForm(ctx.player())) {
                TransformManager.startTransform(ctx.player(), RegPlayerForms.ORIGINAL_SHIFTER, null);
                ShapeShifterCurseFabric.ON_ENABLE_MOD.trigger(ctx.player());
                ctx.player().sendSystemMessage(Component.translatable("info.shape-shifter-curse.on_enable_mod").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        });
    }

    private static void onUpdatePlayerCustomConfig(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        boolean keepOriginalSkin = buf.readBoolean();
        boolean enableFormColor = buf.readBoolean();
        boolean enableFormRandomSound = buf.readBoolean();
        ServerPlayer player = ctx.player();
        PlayerSkinComponent component = RegPlayerSkinComponent.SKIN_SETTINGS.get(player);
        component.setKeepOriginalSkin(keepOriginalSkin);
        component.setEnableFormColor(enableFormColor);
        component.setEnableFormRandomSound(enableFormRandomSound);
        RegPlayerSkinComponent.SKIN_SETTINGS.sync(player);
    }

    private static void onUpdatePlayerCustomColor(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        boolean extraData = buf.readBoolean();
        boolean keepOriginalSkin = false;
        boolean enableFormColorSystem = false;
        if (extraData) {
            keepOriginalSkin = buf.readBoolean();
            enableFormColorSystem = buf.readBoolean();
        }
        int primaryColor = buf.readInt();
        int accentColor1Color = buf.readInt();
        int accentColor2Color = buf.readInt();
        int eyeColorA = buf.readInt();
        int eyeColorB = buf.readInt();
        boolean primaryGreyReverse = buf.readBoolean();
        boolean accent1GreyReverse = buf.readBoolean();
        boolean accent2GreyReverse = buf.readBoolean();
        ServerPlayer player = ctx.player();
        PlayerSkinComponent component = RegPlayerSkinComponent.SKIN_SETTINGS.get(player);
        if (extraData) {
            component.setKeepOriginalSkin(keepOriginalSkin);
            component.setEnableFormColor(enableFormColorSystem);
        }
        component.setFormColor(new FormTextureUtils.ColorSetting(primaryColor, accentColor1Color, accentColor2Color, eyeColorA, eyeColorB, primaryGreyReverse, accent1GreyReverse, accent2GreyReverse));
        RegPlayerSkinComponent.SKIN_SETTINGS.sync(player);
    }

    private static void onUpdatePowerAnimationData(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        ServerPlayer player = ctx.player();
        ResourceLocation animationId = buf.readBoolean() ? buf.readResourceLocation() : null;
        int animationCount = buf.readInt();
        int animationLength = buf.readInt();
        if (player instanceof IPlayerAnimController animPlayer) {
            if (animationId == null) animPlayer.shape_shifter_curse$stopAnimation();
            else if (animationCount >= 0 && animationLength < 0) animPlayer.shape_shifter_curse$playAnimationWithCount(animationId, animationCount);
            else if (animationCount < 0 && animationLength >= 0) animPlayer.shape_shifter_curse$playAnimationWithTime(animationId, animationLength);
            else if (animationCount < 0 && animationLength < 0) animPlayer.shape_shifter_curse$playAnimationLoop(animationId);
            else ShapeShifterCurseFabric.LOGGER.error("Invalid animation data received from player: " + player.getStringUUID());
        }
    }

    private static void onRequestPowerAnimationData(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        ServerPlayer player = ctx.player();
        UUID targetPlayerUuid = buf.readUUID();
        Player targetPlayer = player.getServer().getPlayerList().getPlayer(targetPlayerUuid);
        if (targetPlayer instanceof IPlayerAnimController animPlayer) {
            ModPacketsS2CServer.sendPowerAnimationDataToClient(player, targetPlayerUuid,
                    animPlayer.shape_shifter_curse$getPowerAnimationID(),
                    animPlayer.shape_shifter_curse$getPowerAnimationCount(),
                    animPlayer.shape_shifter_curse$getPowerAnimationTime());
        }
    }

    private static void receiveSetForm(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        ServerPlayer player = ctx.player();
        UUID target = buf.readUUID();
        ResourceLocation formID = ResourceLocation.tryParse(buf.readUtf());
        boolean immediately = buf.readBoolean();
        if (target.equals(player.getUUID()) || player.hasPermissions(2)) {
            ServerPlayer targetPlayer = player.getServer().getPlayerList().getPlayer(target);
            if (targetPlayer != null) {
                IForm form = RegPlayerForms.getPlayerForm(formID);
                if (form != null) {
                    TransformManager.forceTransform(targetPlayer, form, immediately);
                }
            }
        }
    }

    private static void receiveSetPatronForm(BytePayload payload, ServerPlayNetworking.Context ctx) {
        FriendlyByteBuf buf = payload.data();
        ServerPlayer player = ctx.player();
        IForm form = RegPlayerForms.getPlayerForm(ResourceLocation.tryParse(buf.readUtf()));
        if (form instanceof DynamicForm pfd && pfd.PlayerUUIDs.contains(player.getUUID())) {
            TransformManager.forceTransform(player, form, false);
        }
    }

    private static void receiveAddPerk(BytePayload payload, ServerPlayNetworking.Context ctx) {
        ResourceLocation perkTreeId = payload.data().readResourceLocation();
        ResourceLocation perkId = payload.data().readResourceLocation();
        ctx.server().execute(() -> {
            PerkUtils.addPerkFromClient(ctx.player(), perkTreeId, perkId);
        });
    }

    private static void receiveRequestPerkAvailability(BytePayload payload, ServerPlayNetworking.Context ctx) {
        ctx.server().execute(() -> {
            ModPacketsS2CServer.sendPerkAvailabilityFull(ctx.player());
        });
    }

    private static void receiveRequestPerkData(BytePayload payload, ServerPlayNetworking.Context ctx) {
        ctx.server().execute(() -> {
            ModPacketsS2CServer.sendPerkDataFull(ctx.player());
        });
    }

    private static void receiveRequestSetSubForm(BytePayload payload, ServerPlayNetworking.Context ctx) {
        ResourceLocation subFormID = payload.data().readResourceLocation();
        IForm form = RegPlayerForms.getPlayerForm(subFormID);
        IForm playerNowForm = FormUtils.getPlayerForm(ctx.player());
        if (form == null || form.isEquals(playerNowForm)) {
            return;
        }
        IForm fM1 = null;
        IForm fM2 = null;
        if (form instanceof ISubForm subForm && subForm.isSubForm()) {
            fM1 = (subForm).getMasterForm();
        } else {
            fM1 = form;
        }
        if (playerNowForm instanceof ISubForm subForm && subForm.isSubForm()) {
            fM2 = subForm.getMasterForm();
        } else {
            fM2 = playerNowForm;
        }
        if (fM1 == null || !fM1.isEquals(fM2)) {
            return;
        }
        boolean canUseThisForm = FormUtils.isFormCanUse(ctx.player(), form);
        if (!canUseThisForm) {
            return;
        }
        ctx.server().execute(() -> {
            if (!ctx.player().getAbilities().instabuild) {
                boolean findItem = false;
                Inventory playerInventory = ctx.player().getInventory();
                for (int i = 0; i < playerInventory.getContainerSize(); i++) {
                    ItemStack stack = playerInventory.getItem(i);
                    if (stack.is(RegCustomItem.RIPPLE_MIRROR)) {
                        stack.shrink(1);
                        findItem = true;
                        break;
                    }
                }
                if (!findItem) {
                    return;
                }
            }
            TransformManager.forceTransform(ctx.player(), form, false);
        });
    }
}
