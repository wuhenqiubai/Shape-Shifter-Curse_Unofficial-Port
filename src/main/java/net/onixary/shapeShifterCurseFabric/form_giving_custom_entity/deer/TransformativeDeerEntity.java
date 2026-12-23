package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.data.StaticParams;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.ITMob;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import net.onixary.shapeShifterCurseFabric.status_effects.BaseTransformativeStatusEffect;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TransformativeDeerEntity extends Animal implements ITMob, GeoEntity {
    private static final double RESONANCE_RANGE = 4.0;
    private static final int DESPAWN_GRACE_TICKS = 120 * 20;
    private static final int DESPAWN_GRACE_RANGE = 256;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    protected static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("dev_walk");

    public TransformativeDeerEntity(EntityType<? extends Animal> entityType, Level world) {
        super(entityType, world);
    }

    @Override
    public boolean isInvulnerable() {
        // Vanilla combat targeting (including the warden) checks this flag.
        return true;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel serverLevel, DamageSource source) {
        // LivingEntity uses damage for both /kill and void cleanup.
        return !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        // Skip both the crosshair attack ray and projectile collisions, not physical pushes.
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        // Forest chunks can start ticking beyond the vanilla 128-block despawn radius.
        // Give the player time to reach a newly loaded spirit before normal cleanup.
        return tickCount >= DESPAWN_GRACE_TICKS || distanceSquared > DESPAWN_GRACE_RANGE * DESPAWN_GRACE_RANGE;
    }

    public static HitResult interactionTarget(Entity camera, Vec3 start, HitResult original, double reach) {
        // Only right-click can pick a spirit, and only before the first block or other entity.
        Vec3 end = original.getLocation();
        double limit = Math.min(reach * reach, start.distanceToSqr(end));
        var hit = ProjectileUtil.getEntityHitResult(camera, start, end, new AABB(start, end).inflate(1),
                entity -> entity instanceof TransformativeDeerEntity && entity.isAlive(), limit);
        return hit != null ? hit : original;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (level() instanceof ServerLevel world) {
            for (var player : world.players()) {
                if (!canResonate(player)) continue;
                var forms = PlayerFormComponent.COMPONENT.get(player);
                if (forms.seenDeerResonance) continue;
                forms.seenDeerResonance = true;
                player.sendSystemMessage(Component.translatable("info.shape-shifter-curse.deer_resonance")
                        .withStyle(ChatFormatting.LIGHT_PURPLE), false);
            }
            return;
        }
        if (isInvisible()) return;

        // Drift just outside the coat so the opaque model doesn't hide the motes.
        int phase = tickCount + getId();
        if (phase % 40 == 0) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = getBbWidth() * (0.6 + random.nextDouble() * 0.3);
            level().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(angle) * radius, getY(0.4 + random.nextDouble() * 0.6),
                    getZ() + Math.sin(angle) * radius, 0, 0.012 + random.nextDouble() * 0.01, 0);
        }

        if (phase % 25 == 12 && onGround() && !isInWater()) {
            double dx = getX() - xo;
            double dz = getZ() - zo;
            if (dx * dx + dz * dz > 0.0004) {
                level().addParticle(ParticleTypes.END_ROD,
                        getRandomX(0.5), getY() + 0.08, getRandomZ(0.5), 0, 0.006, 0);
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 2.0));
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.25, Ingredient.of(Items.WHEAT), false));
        this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.25));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public static Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ATTACK_DAMAGE, StaticParams.CUSTOM_MOB_DEFAULT_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel world, AgeableMob entity) {
        return null;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.WHEAT);
    }

    @Override
    public float getStatusChance() { return 1.0f; }

    @Override
    public BaseTransformativeStatusEffect getStatusEffect() { return RegTStatusEffect.TO_SIKA_DEER_0_EFFECT; }

    private boolean canResonate(Player player) {
        return distanceToSqr(player) <= RESONANCE_RANGE * RESONANCE_RANGE
                && player.isAlive() && !player.isSpectator()
                && RegPlayerForms.ORIGINAL_SHIFTER.isPlayerForm(player);
    }

    @Override
    public @NotNull InteractionResult mobInteract(Player player, InteractionHand hand) {
        // A failed item use in the main hand also tries the off hand.
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()
                || !isAlive() || !canResonate(player) || !player.hasLineOfSight(this)) {
            return super.mobInteract(player, hand);
        }
        ITMob.applyStatusByChance(getStatusChance(), player, getStatusEffect());
        return level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("sika_deer_3_walk");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("sika_deer_3_idle");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<TransformativeDeerEntity>("locomotion", 3,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}