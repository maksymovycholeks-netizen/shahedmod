package com.example.shahed;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Шахед у польоті. Летить сам до координат (X, Y, Z). Простий: 30 бл/с, реактивний: 50 бл/с.
 * Вибух: простий = 5 ТНТ, реактивний = 10 ТНТ.
 */
public class DroneEntity extends Entity implements ItemSupplier {
    private static final EntityDataAccessor<Boolean> JET =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);

    private double tx, ty = Double.NaN, tz;
    private double cruiseY;
    private boolean configured;
    private int flightTicks;

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
    }

    public void configure(boolean jet, double x, double y, double z) {
        this.entityData.set(JET, jet);
        this.tx = x;
        this.ty = y;
        this.tz = z;
        double base = Double.isNaN(y) ? getY() : Math.max(getY(), y);
        this.cruiseY = base + (jet ? 80 : 50);
        this.configured = true;
    }

    public boolean isJet() {
        return this.entityData.get(JET);
    }

    public double distanceToTarget() {
        double dx = tx - getX(), dz = tz - getZ();
        double h = Math.hypot(dx, dz);
        if (Double.isNaN(ty)) return h;
        double dy = ty - getY();
        return Math.sqrt(h * h + dy * dy);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(isJet() ? ShahedMod.JET_SHAHED : ShahedMod.PROPELLER_SHAHED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(JET, false);
    }

    @Override
    public boolean shouldBeSaved() {
        return false; // дрони не зберігаються при перезапуску світу
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (!configured) {
            discard();
            return;
        }
        flightTicks++;
        boolean jet = isJet();
        double speed = jet ? 50.0 / 20.0 : 30.0 / 20.0; // блоків за тік

        // Тримаємо чанки навколо дрона завантаженими, щоб він летів сам.
        if (flightTicks % 10 == 1) {
            sl.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, chunkPosition(), 2);
        }

        double dx = tx - getX(), dz = tz - getZ();
        double hl = Math.hypot(dx, dz);

        // Якщо Y не вказано - пікіруємо на поверхню біля цілі.
        double effTy = ty;
        if (Double.isNaN(ty) && hl < 160) {
            BlockPos tb = BlockPos.containing(tx, 0, tz);
            if (flightTicks % 10 == 1) {
                sl.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(tb), 2);
            }
            if (sl.hasChunkAt(tb)) {
                effTy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, tb.getX(), tb.getZ());
            }
        }

        // Прибули?
        if (Double.isNaN(effTy)) {
            if (hl <= speed) { explode(sl); return; }
        } else {
            double dy = effTy - getY();
            if (Math.sqrt(hl * hl + dy * dy) <= speed) { explode(sl); return; }
        }
        if (flightTicks > 7000) { explode(sl); return; }

        // Профіль польоту: набір висоти -> крейсерська -> пікірування на ціль.
        double desiredY;
        if (Double.isNaN(effTy)) {
            desiredY = cruiseY;
        } else {
            double diveDist = Math.max(40.0, (cruiseY - effTy) * 1.7);
            desiredY = hl > diveDist ? cruiseY : effTy;
        }
        double s = Mth.clamp((desiredY - getY()) / 8.0, -0.6, 0.6);
        double hx = hl > 1.0E-6 ? dx / hl : 0.0;
        double hz = hl > 1.0E-6 ? dz / hl : 0.0;
        Vec3 dir = new Vec3(hx, s, hz).normalize();
        Vec3 vel = dir.scale(speed);

        setDeltaMovement(vel);
        move(MoverType.SELF, vel);

        if (vel.lengthSqr() > 1.0E-6) {
            double horiz = Math.hypot(vel.x, vel.z);
            setYRot((float) (Mth.atan2(-vel.x, vel.z) * 57.29577951308232));
            setXRot((float) (-Mth.atan2(vel.y, horiz) * 57.29577951308232));
        }

        if (horizontalCollision || verticalCollision) {
            explode(sl);
            return;
        }

        // Різні звуки: простий (гудіння моторчика) і реактивний (свист/гул).
        if (jet) {
            if (flightTicks % 6 == 0) {
                sl.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                        SoundSource.NEUTRAL, 5.0f, 0.6f);
            }
        } else {
            if (flightTicks % 10 == 0) {
                sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEE_LOOP_AGGRESSIVE,
                        SoundSource.NEUTRAL, 4.0f, 0.5f);
            }
        }
    }

    private void explode(ServerLevel sl) {
        if (isRemoved()) return;
        DroneControl.endSessionsFor(this); // зв'язок пропадає, камера вимикається
        double x = getX(), y = getY(), z = getZ();
        int count = isJet() ? 10 : 5; // 10 ТНТ / 5 ТНТ
        discard();
        for (int i = 0; i < count; i++) {
            double ox = i == 0 ? 0 : (random.nextDouble() - 0.5) * 3.0;
            double oy = i == 0 ? 0 : (random.nextDouble() - 0.5) * 2.0;
            double oz = i == 0 ? 0 : (random.nextDouble() - 0.5) * 3.0;
            sl.explode(null, x + ox, y + oy, z + oz, 4.0f, Level.ExplosionInteraction.TNT);
        }
    }
}
