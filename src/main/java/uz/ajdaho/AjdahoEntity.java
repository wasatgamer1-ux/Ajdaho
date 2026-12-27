package uz.ajdaho;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class AjdahoEntity extends PathAwareEntity implements GeoEntity {
    private static final TrackedData<Boolean> RESTING =
            DataTracker.registerData(AjdahoEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenLoop("sleep");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("roar");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Set on the rider's client while the jump key is held. */
    public boolean ascending;
    private int roarTicks;
    private int cooldown;

    public AjdahoEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        setStepHeight(1.0f);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 100.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(RESTING, false);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new WanderAroundFarGoal(this, 0.8) {
            @Override
            public boolean canStart() { return !isResting() && super.canStart(); }
        });
        goalSelector.add(2, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(3, new LookAroundGoal(this));
    }

    public boolean isResting() { return dataTracker.get(RESTING); }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        ActionResult result = super.interactMob(player, hand);
        if (result.isAccepted()) return result;
        if (hasPassengers()) return ActionResult.PASS;
        if (!getWorld().isClient) {
            if (player.isSneaking()) {
                dataTracker.set(RESTING, !isResting());
                getNavigation().stop();
            } else {
                dataTracker.set(RESTING, false);
                player.startRiding(this);
            }
        }
        return ActionResult.success(getWorld().isClient);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof PlayerEntity player ? player : null;
    }

    @Override
    public double getMountedHeightOffset() { return 1.7; }

    @Override
    protected void tickControlled(PlayerEntity player, Vec3d input) {
        super.tickControlled(player, input);
        setRotation(player.getYaw(), player.getPitch() * 0.5f);
        prevYaw = bodyYaw = headYaw = getYaw();
    }

    @Override
    protected Vec3d getControlledMovementInput(PlayerEntity player, Vec3d input) {
        float forward = player.forwardSpeed;
        if (forward < 0) forward *= 0.4f;
        return new Vec3d(player.sidewaysSpeed * 0.5f, 0, forward);
    }

    @Override
    protected float getSaddledSpeed(PlayerEntity player) { return 0.3f; }

    @Override
    public void travel(Vec3d input) {
        if (getControllingPassenger() instanceof PlayerEntity player && isLogicalSideForUpdatingMovement()
                && (ascending || !isOnGround())) {
            // flight: space = up, look down while pressing W = dive
            double y = ascending ? 0.45 : -0.08;
            if (!ascending && input.z > 0 && player.getPitch() > 20) y = -player.getPitch() / 90.0 * 0.7;
            updateVelocity(0.06f, input);
            Vec3d v = getVelocity();
            setVelocity(v.x, y, v.z);
            move(MovementType.SELF, getVelocity());
            setVelocity(getVelocity().multiply(0.91, 1.0, 0.91));
            updateLimbs(false);
            return;
        }
        super.travel(input);
    }

    @Override
    public boolean handleFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void fall(double dy, boolean onGround, BlockState state, BlockPos pos) { }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) { return false; }

    public void roar(PlayerEntity rider) {
        if (cooldown > 0) return;
        cooldown = 100;
        roarTicks = 48; // 2.4 s, the length of the roar animation
        triggerAnim("action", "roar");
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) return;
        if (cooldown > 0) cooldown--;
        if (roarTicks <= 0) return;
        roarTicks--;
        int t = 48 - roarTicks;
        if (t == 8) playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 1.0f);
        if (t >= 11 && t <= 33) breatheFire(t);
    }

    private void breatheFire(int t) {
        Vec3d dir = Vec3d.fromPolar(0, getYaw());
        Vec3d mouth = getPos().add(dir.multiply(2.2)).add(0, 2.1, 0);
        ServerWorld world = (ServerWorld) getWorld();
        for (int i = 1; i <= 6; i++) {
            Vec3d p = mouth.add(dir.multiply(i));
            world.spawnParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 6, i * 0.12, i * 0.12, i * 0.12, 0.02);
        }
        if (t % 5 != 0) return;
        for (Entity e : world.getOtherEntities(this, getBoundingBox().expand(8.0))) {
            if (!(e instanceof LivingEntity target) || hasPassenger(e)) continue;
            Vec3d to = target.getPos().subtract(getPos());
            if (to.length() < 9 && to.normalize().dotProduct(dir) > 0.75) {
                target.damage(getDamageSources().mobAttack(this), 4.0f);
                target.setOnFireFor(5);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 6, state -> {
            if (isResting()) return state.setAndContinue(SLEEP);
            if (!isOnGround() && !isTouchingWater()) return state.setAndContinue(FLY);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "action", 3, state -> PlayState.STOP)
                .triggerableAnim("roar", ROAR));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
