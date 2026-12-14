package net.poo.primordialnight.entity.ai.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.ai.attack.BossAttackAction;
import net.poo.primordialnight.entity.ai.attack.GravityOrbAttack;
import net.poo.primordialnight.entity.ai.attack.VoidSlamAttack;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import net.poo.primordialnight.entity.enums.BossAnimation;
import net.poo.primordialnight.entity.enums.BossPhase;
import net.poo.primordialnight.entity.exceptions.InvalidAttackTargetException;

import java.util.ArrayList;
import java.util.List;

/**
 * Main Combat AI Goal for Yma-Pytu.
 * Coordinates melee animation timing and dynamically selects special attacks using the Strategy Pattern.
 *
 * Responsible: Dev 2
 * OOP Concepts:
 * - Inheritance: extends MeleeAttackGoal
 * - Polymorphism & Strategy Pattern: iterates over List<BossAttackAction> strategies
 *
 * Reference Repositories:
 * - Forge-Tutorial-1.20.X-29-attackAnimation (RhinoAttackGoal.java)
 * - Bosses-of-Mass-Destruction-FORGE-master (ObsidilithMoveLogic.java)
 */
public class YmaPytuAttackGoal extends MeleeAttackGoal {

    private final YmaPytuBossEntity bossEntity;
    private final List<BossAttackAction> attackStrategies;
    private int specialAttackCooldownTicks = 40;

    // Ataque escolhido que está esperando a animação chegar no golpe (null = nenhum)
    private BossAttackAction pendingAttack = null;
    private int windupTicksRemaining = 0;

    // Golpe corpo a corpo com preparo: a animação começa e o dano só sai no impacto dela
    private static final int MELEE_WINDUP_TICKS = 13;        // impacto do YMA_PYTU_ATTACK_V2 em 0,63 s
    private static final int HELD_MELEE_WINDUP_TICKS = 29;   // impacto do YMA_PYTU_ATTACK_HELD em 1,43 s (fase 2)
    private static final int MELEE_RECOVERY_TICKS = 25;      // o boss fica curvado depois do golpe
    private static final double MELEE_HIT_TOLERANCE_SQR = 4.0D; // o alvo pode recuar um pouco durante o preparo
    private int meleeWindupTicks = 0;
    private int meleeCooldownTicks = 0;

    public YmaPytuAttackGoal(PathfinderMob mob, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(mob, speedModifier, followingTargetEvenIfNotSeen);
        this.bossEntity = (YmaPytuBossEntity) mob;
        // ArrayList: lista dinâmica de estratégias. A ordem de inserção define a prioridade
        // (VoidSlam de perto primeiro, GravityOrb à distância depois). Um novo ataque só precisa ser adicionado aqui.
        this.attackStrategies = new ArrayList<>();
        this.attackStrategies.add(new VoidSlamAttack());
        this.attackStrategies.add(new GravityOrbAttack());
    }

    /**
     * Polimorfismo: substitui o golpe instantâneo do MeleeAttackGoal por um golpe com preparo.
     * Aqui só começa a animação; o dano sai em tick(), quando a animação chega no impacto.
     */
    @Override
    protected void checkAndPerformAttack(LivingEntity enemy, double distToEnemySqr) {
        if (this.meleeWindupTicks > 0 || this.meleeCooldownTicks > 0 || this.pendingAttack != null
                || this.bossEntity.isActionLocked()) {
            return;
        }
        if (distToEnemySqr <= this.getAttackReachSqr(enemy)) {
            // Na fase 2, metade dos golpes segura o braço no alto antes de descer (quebra o ritmo)
            boolean heldStrike = this.bossEntity.getBossPhase() != BossPhase.PHASE_ONE && this.mob.getRandom().nextBoolean();
            this.bossEntity.playAnimation(heldStrike ? BossAnimation.ATTACK_HELD : BossAnimation.ATTACK);
            this.bossEntity.setAttacking(true);
            this.meleeWindupTicks = heldStrike ? HELD_MELEE_WINDUP_TICKS : MELEE_WINDUP_TICKS;
        }
    }

    @Override
    public void tick() {
        // Transição para a fase 2: nenhum ataque e nenhum passo até a animação terminar
        if (this.bossEntity.isActionLocked()) {
            this.cancelPendingAttacks();
            this.mob.getNavigation().stop();
            return;
        }

        super.tick();

        // Decrementa o cooldown global de ataques especiais a cada tick
        if (this.specialAttackCooldownTicks > 0) {
            --this.specialAttackCooldownTicks;
        }
        if (this.meleeCooldownTicks > 0) {
            --this.meleeCooldownTicks;
        }

        LivingEntity target = this.bossEntity.getTarget();

        // ── 0. Golpe corpo a corpo em preparação: fica parado e bate no impacto da animação ──
        if (this.meleeWindupTicks > 0) {
            this.mob.getNavigation().stop();
            if (--this.meleeWindupTicks == 0) {
                if (target != null && target.isAlive()
                        && this.mob.distanceToSqr(target) <= this.getAttackReachSqr(target) + MELEE_HIT_TOLERANCE_SQR) {
                    this.mob.doHurtTarget(target);
                }
                this.meleeCooldownTicks = MELEE_RECOVERY_TICKS;
                this.bossEntity.setAttacking(false);
            }
            return;
        }

        // ── 1. Ataque em preparação: espera a animação chegar no momento do impacto ──
        if (this.pendingAttack != null) {
            if (--this.windupTicksRemaining > 0) {
                return;
            }
            //! Tratamento de exceção: alvo inválido no momento do impacto
            /*Polimorfismo: performAttack() chama o executeAttack() correto de cada subclasse (VoidSlamAttack ou
            GravityOrbAttack) e retorna o cooldown em ticks daquele ataque específico. Antes disso a classe abstrata confere
            se o alvo continua válido. Se não continuar, ela lança a InvalidAttackTargetException, que é capturada aqui:
            o ataque é cancelado, o motivo vai para o log e a IA do boss segue funcionando em vez de fechar o jogo.*/
            try {
                this.specialAttackCooldownTicks = this.pendingAttack.performAttack(this.bossEntity, target);
            } catch (InvalidAttackTargetException exception) {
                PrimordialNightMod.LOGGER.debug("Ataque especial cancelado: {}", exception.getMessage());
            }
            this.pendingAttack = null;
            this.bossEntity.setAttacking(false);
            return;
        }

        // Só tenta usar um ataque especial se há alvo e o cooldown já zerou
        if (target != null && this.specialAttackCooldownTicks <= 0) {

            // ── 2. Strategy Pattern: iterar sobre as estratégias de ataque ───────────
            // Percorre a lista em ordem (VoidSlamAttack tem prioridade sobre GravityOrbAttack).
            // O primeiro ataque elegível (canUseAttack() == true) começa a ser preparado.
            for (BossAttackAction strategy : this.attackStrategies) {
                if (strategy.canUseAttack(this.bossEntity, target)) {
                    // Toca a animação do Blockbench e guarda o ataque até o momento do impacto
                    this.bossEntity.playAnimation(strategy.getAnimation());
                    this.bossEntity.setAttacking(true);
                    this.pendingAttack = strategy;
                    this.windupTicksRemaining = strategy.getWindupTicks();

                    // Para na primeira estratégia elegível — apenas um ataque por ciclo
                    break;
                }
            }
        }
    }

    @Override
    public void stop() {
        this.cancelPendingAttacks();
        super.stop();
    }

    private void cancelPendingAttacks() {
        this.pendingAttack = null;
        this.meleeWindupTicks = 0;
        this.bossEntity.setAttacking(false);
    }
}
