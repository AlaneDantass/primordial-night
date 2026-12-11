package net.poo.primordialnight.entity.ai.attack;

import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.poo.primordialnight.entity.ModEntities;
import net.poo.primordialnight.entity.custom.GravityOrbProjectileEntity;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import net.poo.primordialnight.entity.enums.BossAnimation;
import net.poo.primordialnight.entity.enums.BossPhase;

/**
 * Phase 2 Attack: Zero-Gravity Orbs ("Esferas de Gravidade Zero").
 * Unlocked only when Yma-Pytu enters BossPhase.ENRAGED (< 50% HP).
 * Fires GravityOrbProjectileEntity towards the target, inflicting short Levitation and Darkness.
 *
 * Responsible: Dev 2
 * OOP Concepts:
 * - Inheritance: extends AbstractBossAttack
 * - Polymorphism: @Override executeAttack()
 *
 * Reference Repositories:
 * - mirror-abyss-main (MirrorEater.java & VoidBolt.java)
 * - AlexsMobs-1.20 (EntityVoidWormShot.java)
 */
public class GravityOrbAttack extends AbstractBossAttack {

    private static final int ORB_ATTACK_COOLDOWN_TICKS = 50;
    private static final float ORB_BASE_DAMAGE = 4.0F;
    // Na animação YMA_PYTU_CAST o braço termina de erguer por volta de 0.6s (12 ticks)
    private static final int CAST_WINDUP_TICKS = 12;

    public GravityOrbAttack() {
        super(ORB_ATTACK_COOLDOWN_TICKS, ORB_BASE_DAMAGE, BossPhase.ENRAGED);
    }

    @Override
    public BossAnimation getAnimation() {
        return BossAnimation.CAST;
    }

    // Altura do vazio no peito do modelo (44 px de 16 = 2,75 blocos) e distância à frente do corpo
    private static final double ORB_CHEST_HEIGHT = 2.75D;
    private static final double ORB_FORWARD_OFFSET = 1.0D;

    @Override
    public int getWindupTicks() {
        return CAST_WINDUP_TICKS;
    }

    @Override
    protected void executeAttack(YmaPytuBossEntity boss, LivingEntity target) {
        // ── 1. Ponto de disparo: o vazio do peito do boss, um pouco à frente do corpo ──
        Vec3 look = Vec3.directionFromRotation(0.0F, boss.yBodyRot);
        double startX = boss.getX() + look.x * ORB_FORWARD_OFFSET;
        double startY = boss.getY() + ORB_CHEST_HEIGHT;
        double startZ = boss.getZ() + look.z * ORB_FORWARD_OFFSET;

        // Direção do ponto de disparo ao centro do alvo
        // target.getY() + target.getBbHeight() / 2.0 = centro vertical do alvo
        double dx = target.getX() - startX;
        double dy = (target.getY() + target.getBbHeight() / 2.0) - startY;
        double dz = target.getZ() - startZ;

        // ── 2. Instanciar o projétil apontando na direção calculada ───────────────
        // O construtor do Minecraft coloca o orbe nos PÉS do boss; com a direção apontando
        // para baixo ele batia no chão na hora. Por isso reposicionamos no peito logo em seguida.
        GravityOrbProjectileEntity orb = new GravityOrbProjectileEntity(
                ModEntities.GRAVITY_ORB_PROJECTILE.get(),
                boss, dx, dy, dz,
                boss.level()
        );
        orb.setPos(startX, startY, startZ);

        // ── 3. Spawnar no mundo e tocar som de disparo ────────────────────────────
        boss.level().addFreshEntity(orb);

        // Som de disparo: Enderman teleport (temático ao vazio), pitch grave
        boss.level().playSound(
                null,
                boss.getX(), boss.getEyeY(), boss.getZ(),
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE,
                1.0F,
                0.5F
        );
    }
}
