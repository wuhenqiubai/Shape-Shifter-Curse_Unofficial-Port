package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.networking.ModPackets;
import net.onixary.shapeShifterCurseFabric.networking.BytePayload;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusEffect;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.data.StaticParams;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.ITMob;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import net.onixary.shapeShifterCurseFabric.status_effects.BaseTransformativeStatusEffect;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusEffect;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.network.FriendlyByteBuf;

public class TransformativeDeerEntity extends AnimalEntity implements ITMob, GeoEntity {
    private static final double RESONANCE_RANGE = 4.0;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public TransformativeDeerEntity(EntityType<? extends Animal> entityType, Level world) {
        super(entityType, world);
    }

    @Override
    public boolean isInvulnerable() {
        // Vanilla combat targeting (including the warden) checks this flag.
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        // LivingEntity uses damage for both /kill and void cleanup.
        return !source.isOf(DamageTypes.GENERIC_KILL) && !source.isOf(DamageTypes.OUT_OF_WORLD);
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canHit() {
        // Skip both the crosshair attack ray and projectile collisions, not physical pushes.
        return false;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        // Opt back into MobEntity's distance rules for non-persistent spirits.
        return true;
    }

    public static HitResult interactionTarget(Entity camera, Vec3d start, HitResult original, double reach) {
        // Only right-click can pick a spirit, and only before the first block or other entity.
        Vec3d end = original.getPos();
        double limit = Math.min(reach * reach, start.squaredDistanceTo(end));
        var hit = ProjectileUtil.raycast(camera, start, end, new Box(start, end).expand(1),
                entity -> entity instanceof TransformativeDeerEntity && entity.isAlive(), limit);
        return hit != null ? hit : original;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (getWorld() instanceof ServerWorld world) {
            for (var player : world.getPlayers()) {
                if (!canResonate(player)) continue;
                var forms = PlayerFormComponent.COMPONENT.get(player);
                if (forms.seenDeerResonance) continue;
                forms.seenDeerResonance = true;
                player.sendMessage(Text.translatable("info.shape-shifter-curse.deer_resonance")
                        .formatted(Formatting.LIGHT_PURPLE), false);
            }
            return;
        }
        if (isInvisible()) return;

        // Drift just outside the coat so the opaque model doesn't hide the motes.
        int phase = age + getId();
        if (phase % 40 == 0) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = getWidth() * (0.6 + random.nextDouble() * 0.3);
            getWorld().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(angle) * radius, getBodyY(0.4 + random.nextDouble() * 0.6),
                    getZ() + Math.sin(angle) * radius, 0, 0.012 + random.nextDouble() * 0.01, 0);
        }

        if (phase % 25 == 12 && isOnGround() && !isTouchingWater()) {
            double dx = getX() - prevX;
            double dz = getZ() - prevZ;
            if (dx * dx + dz * dz > 0.0004) {
                getWorld().addParticle(ParticleTypes.END_ROD,
                        getParticleX(0.5), getY() + 0.08, getParticleZ(0.5), 0, 0.006, 0);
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
        return Mob.createMobAttributes()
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
        return squaredDistanceTo(player) <= RESONANCE_RANGE * RESONANCE_RANGE
                && player.isAlive() && !player.isSpectator()
                && RegPlayerForms.ORIGINAL_SHIFTER.isPlayerForm(player);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // A failed item use in the main hand also tries the off hand.
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandStack().isEmpty()
                || !isAlive() || !canResonate(player) || !player.canSee(this)) {
            return super.mobInteract(player, hand);
        }
        ITMob.applyStatusByChance(getStatusChance(), player, getStatusEffect());
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("sika_deer_3_walk");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("sika_deer_3_idle");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "locomotion", 3,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
