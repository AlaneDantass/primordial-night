package net.poo.primordialnight.entity.ai.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.poo.primordialnight.entity.ai.attack.BossAttackAction;
import net.poo.primordialnight.entity.ai.attack.GravityOrbAttack;
import net.poo.primordialnight.entity.ai.attack.VoidSlamAttack;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;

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

    public YmaPytuAttackGoal(PathfinderMob mob, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(mob, speedModifier, followingTargetEvenIfNotSeen);
        this.bossEntity = (YmaPytuBossEntity) mob;
        // ArrayList: lista dinâmica de estratégias. A ordem de inserção define a prioridade
        // (VoidSlam de perto primeiro, GravityOrb à distância depois). Um novo ataque só precisa ser adicionado aqui.
        this.attackStrategies = new ArrayList<>();
        this.attackStrategies.add(new VoidSlamAttack());
        this.attackStrategies.add(new GravityOrbAttack());
    }

    @Override
    public void tick() {
        super.tick();

        // Decrementa o cooldown global de ataques especiais a cada tick
        if (this.specialAttackCooldownTicks > 0) {
            --this.specialAttackCooldownTicks;
        }

        LivingEntity target = this.bossEntity.getTarget();

        // ── 1. Ataque em preparação: espera a animação chegar no momento do impacto ──
        if (this.pendingAttack != null) {
            if (--this.windupTicksRemaining > 0) {
                return;
            }
            if (target != null && target.isAlive()) {
                // Polimorfismo: performAttack() chama o executeAttack() correto
                // de cada subclasse (VoidSlamAttack ou GravityOrbAttack).
                // Retorna o cooldown em ticks daquele ataque específico.
                this.specialAttackCooldownTicks = this.pendingAttack.performAttack(this.bossEntity, target);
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
        this.pendingAttack = null;
        this.bossEntity.setAttacking(false);
        super.stop();
    }
}
