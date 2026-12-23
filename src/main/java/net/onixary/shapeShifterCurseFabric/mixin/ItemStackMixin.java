package net.onixary.shapeShifterCurseFabric.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.additional_power.IsMorphScaleItemCondition;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.ITransformReason;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import net.onixary.shapeShifterCurseFabric.player_form.utils.TransformManager;
import net.onixary.shapeShifterCurseFabric.status_effects.BaseTransformativeStatusEffect;
import net.onixary.shapeShifterCurseFabric.status_effects.attachment.EffectManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(
            method = "finishUsingItem",
            at = @At("HEAD")
    )
    private void shape_shifter_curse$onFinishUsing(Level world, LivingEntity user, CallbackInfoReturnable<ItemStack> cir,
            @Share("milkEffects") LocalRef<List<MobEffectInstance>> milkEffects) {
        if (!world.isClientSide() && user instanceof ServerPlayer player) {
            ItemStack stack = (ItemStack) (Object) this;
            if(stack.getItem() == Items.GOLDEN_APPLE || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE){
                IForm currentForm = FormUtils.getPlayerForm(player);
                if(!FormUtils.NoInstinct.hasFlag(currentForm) && !FormUtils.LockInstinct.hasFlag(currentForm)){
                    ShapeShifterCurseFabric.ON_USE_GOLDEN_APPLE.trigger(player);
                }
                if (EffectManager.hasTransformativeEffect(player)) {
                    player.sendSystemMessage(Component.translatable("info.shape-shifter-curse.transformative_effect_cure").withStyle(ChatFormatting.YELLOW));
                    EffectManager.clearTransformativeEffect(player);
                }
                // if (FormUtils.InitialForm.hasFlag(currentForm) && InstinctUtils.getInstinctValuePercent(player) < 0.1) {
                // 初始阶段可以吃金苹果还原
                if (FormUtils.InitialForm.hasFlag(currentForm)) {
                    player.sendSystemMessage(Component.translatable("info.shape-shifter-curse.transformative_effect_cure").withStyle(ChatFormatting.YELLOW));
                    IForm nextForm = currentForm._getPrevForm(player, ITransformReason.ItemReasonBuilder.apply(stack));
                    if (nextForm != currentForm) {
                        PlayerFormComponent.COMPONENT.get(player).lastTransformByCure = true;
                        TransformManager.startTransform(player, nextForm, null);
                    }
                }
            } else if (stack.getItem() == Items.MILK_BUCKET) {
                // 指令等来源可能使用普通 StatusEffectInstance，按效果类型保留本次饮奶前的原实例。
                List<MobEffectInstance> effects = player.getActiveEffects().stream()
                        .filter(effect -> effect.getEffect().value() instanceof BaseTransformativeStatusEffect)
                        .toList();
                if (!effects.isEmpty()) {
                    player.sendSystemMessage(Component.translatable("info.shape-shifter-curse.milk_cannot_remove_effect").withStyle(ChatFormatting.YELLOW));
                    milkEffects.set(effects);
                    effects.forEach(effect -> player.getActiveEffectsMap().remove(effect.getEffect()));
                }
            }
        }
    }

    @Inject(method = "finishUsingItem", at = @At("TAIL"))
    private void shape_shifter_curse$onFinishUsingEnd(Level world, LivingEntity user, CallbackInfoReturnable<ItemStack> cir,
            @Share("milkEffects") LocalRef<List<MobEffectInstance>> milkEffects) {
        List<MobEffectInstance> effects = milkEffects.get();
        if (effects != null) {
            effects.forEach(effect -> user.getActiveEffectsMap().put(effect.getEffect(), effect));
        }
    }

	@Inject(method = "getTooltipLines", at = @At("TAIL"))
	private void shape_shifter_curse$getTooltip(TooltipContext context, Player player, TooltipFlag tooltipFlag, CallbackInfoReturnable<List<Component>> cir) {
		ItemStack realThis = (ItemStack) (Object) this;
		List<Component> tooltip = cir.getReturnValue();
		var nbt = realThis.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (nbt != null) {
			var compound = nbt.copyTag();
			if (compound.contains("MorphScaleItem") && compound.getBooleanOr("MorphScaleItem", false)) {
				tooltip.add(Component.translatable("tooltip.shape_shifter_curse.morphscale_item").withStyle(ChatFormatting.GRAY));
			}
			if (compound.contains(IsMorphScaleItemCondition.IsMorphScaleFoodTagName) && compound.getBooleanOr(IsMorphScaleItemCondition.IsMorphScaleFoodTagName, false)) {
				tooltip.add(Component.translatable("tooltip.shape_shifter_curse.morphscale_food").withStyle(ChatFormatting.GRAY));
			}
		}
	}
}