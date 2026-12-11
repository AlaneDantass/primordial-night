package net.poo.primordialnight.entity.ai.goal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import net.poo.primordialnight.entity.enums.BossAnimation;

import java.util.EnumSet;

/**
 * Shadow Step AI Goal ("Passo nas Sombras").
 * Because Yma-Pytu is the living darkness of The End, if the target player runs too far away,
 * the Boss dissolves into shadow particles and reappears directly behind the target.
 *
 * Responsible: Dev 2
 * OOP Concepts:
 * - Inheritance: extends Goal (Minecraft AI base class)
 * - Polymorphism: @Override canUse(), start()
 *
 * Reference Repository:
 * - Bosses-of-Mass-Destruction-FORGE-master (entity/custom/lich/TeleportAction.java)
 */
public class TeleportBehindTargetGoal extends Goal {

    private static final double MIN_DISTANCE_TO_TELEPORT_SQR = 144.0D; // 12 blocks squared
    private static final int    TELEPORT_COOLDOWN_TICKS       = 100;
    private static final double BEHIND_OFFSET_BLOCKS          = 2.0D;
    // A animação YMA_PYTU_TELEPORT_V2 achata o corpo até sumir em 1,04 s; o salto acontece nesse tick
    private static final int    TELEPORT_WINDUP_TICKS         = 21;

    private final YmaPytuBossEntity boss;
    private int cooldownTimer = 0;
    private int windupTicks = 0;

    public TeleportBehindTargetGoal(YmaPytuBossEntity boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    /**
     * Verifica a cada tick se o teleporte deve ser ativado.
     * Condições: cooldown zerado, alvo vivo e distância ≥ 12 blocos.
     */
    @Override
    public boolean canUse() {
        if (this.cooldownTimer > 0) {
            --this.cooldownTimer;
            return false;
        }
        if (this.boss.isAttacking() || this.boss.isActionLocked()) {
            return false;
        }
        LivingEntity target = this.boss.getTarget();
        return target != null
                && target.isAlive()
                && this.boss.distanceToSqr(target) >= MIN_DISTANCE_TO_TELEPORT_SQR;
    }

    /**
     * Começa o teleporte: o boss para, toca a animação TELEPORT e, quando o corpo some
     * (TELEPORT_WINDUP_TICKS depois), tick() chama teleportBehind().
     */
    @Override
    public void start() {
        this.cooldownTimer = TELEPORT_COOLDOWN_TICKS;
        this.windupTicks = TELEPORT_WINDUP_TICKS;
        this.boss.getNavigation().stop();
        this.boss.playAnimation(BossAnimation.TELEPORT); // dobra o corpo e some antes de saltar
    }

    @Override
    public boolean canContinueToUse() {
        // Cena roteirizada (fúria ou introdução do último suspiro) interrompe um teleporte em preparo
        return this.windupTicks > 0 && !this.boss.isActionLocked();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.boss.getTarget();
        this.boss.getNavigation().stop();
        if (target != null) {
            this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
        if (--this.windupTicks == 0) {
            this.teleportBehind(target);
        }
    }

    @Override
    public void stop() {
        this.windupTicks = 0;
    }

    /**
     * Executa o salto:
     * 1. Calcula posição 2 blocos atrás do alvo.
     * 2. Valida que o chão abaixo é sólido (evita cair no vazio do End).
     * 3. Emite partículas + som de saída, teleporta, emite partículas + som de chegada.
     */
    private void teleportBehind(LivingEntity target) {
        if (target == null || !target.isAlive()) return;

        // ── 1. Posição atrás do alvo ─────────────────────────────────────────────
        // getLookAngle() retorna o vetor unitário para onde o alvo está olhando.
        // Tenta primeiro 2 blocos nas costas; se não couber (parede da arena, pilar),
        // tenta os lados e depois a frente do alvo. Se nada servir, cancela.
        Vec3 look = target.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            flat = new Vec3(0.0D, 0.0D, 1.0D);
        }
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0.0D, flat.x);
        Vec3[] offsets = {
                flat.scale(-BEHIND_OFFSET_BLOCKS),
                side.scale(BEHIND_OFFSET_BLOCKS + 1.0D),
                side.scale(-(BEHIND_OFFSET_BLOCKS + 1.0D)),
                flat.scale(BEHIND_OFFSET_BLOCKS + 1.0D)
        };

        Vec3 destination = null;
        for (Vec3 offset : offsets) {
            destination = this.findSafeLanding(target.getX() + offset.x, target.getY(), target.getZ() + offset.z);
            if (destination != null) {
                break;
            }
        }
        if (destination == null) return; // nenhum lugar seguro: cancela o teleporte
        double destX = destination.x;
        double destY = destination.y;
        double destZ = destination.z;

        // ── 3. Efeitos de saída (posição original do boss) ───────────────────────
        spawnTeleportEffects(this.boss.getX(), this.boss.getY(), this.boss.getZ());

        // ── 4. Teleportar o boss ──────────────────────────────────────────────────
        this.boss.teleportTo(destX, destY, destZ);

        // ── 5. Efeitos de chegada (nova posição) ─────────────────────────────────
        spawnTeleportEffects(destX, destY, destZ);

        // Faz o boss olhar para o alvo imediatamente após o teleporte
        this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    /**
     * Procura onde pousar perto de (x, y, z):
     * 1. Desce até 3 blocos procurando chão sólido (proteção contra o vazio do End).
     * 2. Confere se o corpo inteiro do boss cabe ali, sem blocos dentro da caixa de colisão
     *    (antes ele podia parar dentro da parede de crying obsidian e sufocar).
     * Retorna null se não houver lugar seguro.
     */
    private Vec3 findSafeLanding(double x, double y, double z) {
        BlockPos start = BlockPos.containing(x, y, z);
        for (int i = 1; i <= 4; i++) {
            BlockPos ground = start.above(1).below(i);
            if (this.boss.level().getBlockState(ground).isSolid()) {
                double landY = ground.getY() + 1;
                AABB box = this.boss.getBoundingBox().move(x - this.boss.getX(), landY - this.boss.getY(), z - this.boss.getZ());
                if (this.boss.level().noCollision(this.boss, box)) {
                    return new Vec3(x, landY, z);
                }
                return null;
            }
        }
        return null;
    }

    /**
     * Emite partículas e som de teleporte em um dado ponto.
     * Reutilizado nos pontos de saída e chegada (princípio DRY).
     */
    private void spawnTeleportEffects(double x, double y, double z) {
        if (!(this.boss.level() instanceof ServerLevel serverLevel)) return;

        // Partículas de portal (swirl roxo característico)
        serverLevel.sendParticles(ParticleTypes.PORTAL,
                x, y + 1.0, z,
                40, 0.5, 0.8, 0.5, 0.3);

        // Fumaça pesada para reforçar a dissolução/materialização
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                x, y + 1.0, z,
                12, 0.4, 0.6, 0.4, 0.02);

        // Som de teleporte do Enderman — temático ao vazio
        serverLevel.playSound(null, x, y, z,
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE,
                1.2F, 0.7F);
    }
}
