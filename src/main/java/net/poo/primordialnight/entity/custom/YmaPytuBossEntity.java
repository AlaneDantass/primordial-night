package net.poo.primordialnight.entity.custom;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.poo.primordialnight.entity.ai.goal.TeleportBehindTargetGoal;
import net.poo.primordialnight.entity.ai.goal.YmaPytuAttackGoal;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.enums.BossAnimation;
import net.poo.primordialnight.entity.enums.BossPhase;
import net.poo.primordialnight.entity.exceptions.InvalidBossPhaseException;
import net.poo.primordialnight.procedures.DragonArenaFinalStandProcedure;
import net.poo.primordialnight.procedures.SanctuaryArenaBuilderProcedure;
import net.poo.primordialnight.sound.ModSounds;

/**
 * Main Boss Entity: Yma-Pytu, The First Night (Titanic Void Golem of The End).
 *
 * Responsible: Dev 1 (Entity Architecture, Lifecycle, Boss Bar & Phase State Machine)
 *
 * OOP Concepts Applied:
 * - Inheritance: extends Monster (reuses pathfinding, health, combat, and collision logic)
 * - Polymorphism (@Override): registerGoals(), customServerAiStep(), startSeenByPlayer(),
 *   stopSeenByPlayer(), spawnAtLocation(), tick()
 * - Encapsulation: private final ServerBossEvent and SynchedEntityData accessors
 * - State Machine: transitions from BossPhase.PHASE_ONE to BossPhase.ENRAGED below 50% HP
 *
 * Reference Repositories:
 * - mirror-abyss-main (MirrorEater.java -> ServerBossEvent & SynchedEntityData PHASE)
 * - Bosses-of-Mass-Destruction-FORGE-master (ObsidilithEntity.java -> Purple Notched Boss Bar)
 * - AlexsMobs-1.20 (EntityVoidWorm.java -> Void-safe glowing loot in spawnAtLocation)
 * - Forge-Tutorial-1.20.X-29-attackAnimation (RhinoEntity.java -> AnimationState sync)
 */
public class YmaPytuBossEntity extends Monster {

    private static final EntityDataAccessor<Boolean> ATTACKING =
            SynchedEntityData.defineId(YmaPytuBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(YmaPytuBossEntity.class, EntityDataSerializers.INT);

    public static final double MAX_HEALTH = 300.0D;
    public static final double BASE_MOVEMENT_SPEED = 0.25D;
    public static final double BASE_ATTACK_DAMAGE = 7.0D;
    public static final double BASE_ARMOR = 10.0D;
    public static final float ENRAGED_HEALTH_THRESHOLD_RATIO = 0.50F; //proporção do limiar de vida para o estado de fúria

    // Último suspiro: ao chegar nesta vida o boss leva todos ao pódio do dragão, onde cristais o curam devagar
    public static final float FINAL_STAND_HEALTH = 20.0F;
    public static final float CRYSTAL_HEAL_PER_SECOND = 0.25F; //cura por cristal vivo, por segundo
    private static final int CRYSTAL_HEAL_INTERVAL_TICKS = 20;
    private static final int BEAM_UPDATE_INTERVAL_TICKS = 5; //os raios acompanham o boss com mais frequência que a cura
    private static final double BEAM_HEAD_OFFSET = 0.5D; //o raio termina logo acima da cabeça, como no dragão
    private static final int ARENA_ROAM_RADIUS = DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS - 3; //mantém o boss dentro da muralha da arena
    private static final int TAUNT_MIN_TICKS = 300;
    private static final int TAUNT_MAX_TICKS = 500;
    private static final List<String> TAUNTS = List.of(
            "Essa arena é minha!",
            "Você é fraco.",
            "O Dragão do Fim nunca vai se comparar a mim!",
            "Seus cristais, minha força.",
            "Ajoelhe-se diante da Primeira Noite.",
            "Fuja enquanto ainda pode... ah, o portal está fechado.");
    private static final double DROP_POP_SPEED = 0.2D; //impulso inicial do drop: ele pula um pouco e cai com gravidade normal
    private static final double DROP_PODIUM_MIN_DISTANCE = 6.0D; //distância mínima do pódio do End para o loot não cair em cima do ovo
    private static final String[] SUMMON_DIALOGUE = {
            "Então foi você que ouviu os Endermans...",
            "Não gosto nada do que você está fazendo.",
            "Você não vai conseguir salvá-los.",
            "Você é só mais um que vai morrer pelo tormento dos outros."};
    private static final int SUMMON_DIALOGUE_INTERVAL_TICKS = 40;

    // Morte no estilo do Ender Dragon: 10 s subindo, com raios de luz, explosões no fim e loot só no final
    private static final int DRAGON_DEATH_TICKS = 200;
    private static final int BOSS_DEATH_XP = 6000;
    private static final int DRAGON_DEATH_SOUND_EVENT = 1028; //evento global de som da morte do Ender Dragon (LevelEvent não existe na 1.20.1)
    private static final double DEATH_RISE_PER_TICK = 0.1D;

    // Estados de animação (só usados no cliente). O YmaPytuModel lê cada um e toca a animação do Blockbench.
    @Nullable
    private Vec3 deathStartPos; //onde o boss morreu, antes de subir: é aí que o loot cai
    private int summonDialogueTicks = -1; //-1 = sem fala em andamento (não é salvo)
    private DamageSource deathSource; //quem matou: o loot é calculado com ele só no fim da morte
    public final AnimationState idleAnimationState = new AnimationState();
    public final AnimationState attackAnimationState = new AnimationState();
    public final AnimationState slamAnimationState = new AnimationState();
    public final AnimationState castAnimationState = new AnimationState();
    public final AnimationState enrageAnimationState = new AnimationState();
    public final AnimationState deathAnimationState = new AnimationState();
    public final AnimationState attackHeldAnimationState = new AnimationState();
    public final AnimationState teleportAnimationState = new AnimationState();

    // Transições suaves (só no cliente): a animação de combate entra em 3 ticks e sai em 6,
    // enquanto o IDLE faz o contrário. Evita o "pulo" de pose quando uma animação começa ou termina.
    private static final float COMBAT_FADE_IN_TICKS = 3.0F;
    private static final float COMBAT_FADE_OUT_TICKS = 6.0F;
    private AnimationState activeCombatState = null;
    private int combatStartTick = 0;
    private int combatEndTick = 0;

    // Transição para a fase 2 (só no servidor): o boss fica parado enquanto a animação ENRAGE (6,6 s) toca.
    // A ruptura da animação acontece em 4,4 s; é nesse tick que sai a explosão de partículas.
    private static final int ENRAGE_RUPTURE_TICK = 88;
    private int enrageTransitionTicks = 0;
    private static final int FINAL_STAND_INTRO_TICKS = 60; //~3 s de cena antes do último suspiro
    private static final int INTRO_SHOCKWAVE_TICK = 15;
    private static final int INTRO_LINE_2_TICK = 35;
    private static final int INTRO_LINE_3_TICK = 50;
    private static final int ARENA_BUILD_MARGIN_TICKS = 5; //a arena termina de subir antes do fim da cena
    private static final int ARENA_BUILD_SLICES_PER_TICK =
            (2 * DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS + FINAL_STAND_INTRO_TICKS - ARENA_BUILD_MARGIN_TICKS)
                    / (FINAL_STAND_INTRO_TICKS - ARENA_BUILD_MARGIN_TICKS); //teto de (2R+1) / ticks disponíveis
    private static final int INTRO_PARTICLE_INTERVAL_TICKS = 10;
    private static final String[] FINAL_STAND_INTRO_LINES = {
            "Basta! Vocês acham que me venceram?",
            "Sintam o peso da Primeira Noite!",
            "Esta arena é pequena demais para o nosso fim...",
            "Venham. Testemunhem meu verdadeiro trono!"
    };
    // Anéis de Presas do Invocador durante as cenas: a onda interna sai na hora e a externa 6 ticks depois
    private static final int FANG_RING_INTERVAL_TICKS = 20;
    private static final double FANG_INNER_RADIUS = 2.5D;
    private static final int FANG_INNER_COUNT = 10;
    private static final int FANG_INNER_WARMUP_TICKS = 0;
    private static final double FANG_OUTER_RADIUS = 4.5D;
    private static final int FANG_OUTER_COUNT = 16;
    private static final int FANG_OUTER_WARMUP_TICKS = 6;
    private int fangRingCooldownTicks = 0;
    private int arenaBuildNextX = -DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS; //próxima fatia X da arena em construção (não salvo: após reinício recomeça do início)
    @Nullable
    private BlockPos introPodiumTop; //pódio calculado no início da cena
    private int finalStandIntroTicks = 0; //não é salvo: se o servidor reiniciar no meio, o fallback recomeça a cena

    // Estado do último suspiro (só no servidor, salvo no NBT)
    private boolean finalStandStarted = false;
    @Nullable
    private BlockPos sanctuaryArenaCenter; //centro da arena do ritual, desmontada ao fim da cena do último suspiro

    @Nullable
    private Integer dragonArenaFloorY; //Y do piso da arena do último suspiro, desmontada quando o boss some

    public void setSanctuaryArenaCenter(BlockPos center) {
        this.sanctuaryArenaCenter = center;
    }
    // Pedidos de ajuda dos Endermen e paralisia pelo Olho do Fim (não salvos: recomeçam ao recarregar)
    private static final int ENDERMAN_PLEA_INITIAL_TICKS = 100;
    private static final int ENDERMAN_PLEA_MIN_TICKS = 400;
    private static final int ENDERMAN_PLEA_MAX_TICKS = 700;
    private static final int STUN_DURATION_TICKS = 80;
    private static final int STUN_IMMUNITY_TICKS = 200; //contada depois que a paralisia termina
    private static final int STUN_PARTICLE_INTERVAL_TICKS = 5;
    private static final int STUN_RING_POINTS = 12;
    private static final double STUN_RING_RADIUS = 1.2D;
    private int endermanPleaCooldownTicks = 0;
    private int stunTicks = 0;
    private int stunImmunityTicks = 0;
    private boolean roamRestrictionPending = false; //restrictTo não é salvo: reaplicado no primeiro tick após carregar
    private int tauntCooldownTicks = 0;
    private int lastTauntIndex = -1;
    private List<BlockPos> removedPortalBlocks = new ArrayList<>();

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.primordialnight.yma_pytu_boss"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_10
    );
//=================================================================================================================================================================
    //CONSTRUTOR Do BOSS
    public YmaPytuBossEntity(EntityType<? extends Monster> entityType, Level level) { //padrão: toda entidade precisa de um tipo e nível ao nascr
        super(entityType, level); //chama o construtor da classe Monster
        this.xpReward = 0; //o xp é entregue em rajadas durante a morte (tickDeath), então o drop padrão fica desligado
    }


    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, BASE_MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)
                .add(Attributes.ARMOR, BASE_ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
                
                // *! Não adicionei no construtor oficial do bos porque o costrutor vai ser usado para cada monstro que for invocado, mas nosso caso nosso boss terá atributos fixo
                // *! como solução usei a classe auxiliar "ModEventBusEvents" que é a comunicadora dos atributos que o nosso boss terá caso seja invocado no jogo. Agora estamos chamando createAttributes dela*/
            }


    // SINCRONIZAÇÃO DE DADOS ENTRE SERVIDOR E CLIENTE.
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData(); //SynchedData= dados sincronizados com o computador do cliente quando o boss ataca ou muda de fase
        this.entityData.define(ATTACKING, false);
        this.entityData.define(DATA_PHASE, BossPhase.PHASE_ONE.getPhaseId());
    }
    
    //! Cérebro do boss: as metas (Goals) do Minecraft
    /*Essa parte é uma arquitetura nativa dos mods do mine. Cada meta (Goal) é uma classe separada e o número é a
    prioridade: quanto menor, mais importante. A cada tick o goalSelector escolhe a meta de maior prioridade que pode rodar
    (canUse) e pausa as que usam os mesmos controles (movimento, olhar). O goalSelector decide o que o boss FAZ, e o
    targetSelector decide QUEM ele ataca. Aqui aparece herança e polimorfismo: TeleportBehindTargetGoal e YmaPytuAttackGoal
    são metas nossas que herdam de Goal e MeleeAttackGoal, e o Minecraft chama os métodos delas sem saber qual é qual.*/

    @Override
    protected void registerGoals() { //quantifica a prioridade do cérebro do boss (goal=meta/objetivo)
        this.goalSelector.addGoal(0, new FloatGoal(this)); //boair na água caso caia
        // O teleporte vem antes do ataque: os dois usam os controles de movimento, e com o ataque na frente
        // o teleporte nunca começava. Ele só dispara quando o alvo está a 12+ blocos e nenhum ataque está em preparo.
        this.goalSelector.addGoal(1, new TeleportBehindTargetGoal(this)); // teleportar indo atrás do alvo
        this.goalSelector.addGoal(2, new YmaPytuAttackGoal(this, 1.0D, true)); //atacar o alvo
        // Vagar pela arena só vale depois do último suspiro; antes disso o comportamento não muda
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return YmaPytuBossEntity.this.finalStandStarted && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return YmaPytuBossEntity.this.finalStandStarted && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8D) {
            @Override
            public boolean canUse() {
                return YmaPytuBossEntity.this.finalStandStarted && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return YmaPytuBossEntity.this.finalStandStarted && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F)); 
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this)); //olhar ao redor atoa, caso nada esteja acontecendo

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));  //revidar quem bateu nele
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true)); //procurar alvo mais próximo 
    }



    @Override
    public void tick() { //Tick = o "pulso cardíaco"
        super.tick();
        if (this.level().isClientSide()) { //verifica se está do lado do cliente, ou seja, rodando na máquina do jogador que desenha os gráficos
            this.setupAnimationStates();
        }

        //*! esse trecho roda 20 por segundo no jogo durante a vida do monstro */
    }

    //RENDERIZAÇÃO DOS GRÁFICOS
    private void setupAnimationStates() {
        // O IDLE fica sempre em loop; o modelo diminui o peso dele enquanto um ataque toca
        this.idleAnimationState.startIfStopped(this.tickCount);

        this.spawnAmbientParticles();

        // Terminada a animação de combate (e o tempo de saída suave), desliga o AnimationState
        if (this.activeCombatState != null && this.activeCombatState != this.deathAnimationState
                && this.tickCount > this.combatEndTick + COMBAT_FADE_OUT_TICKS) {
            this.activeCombatState.stop();
            this.activeCombatState = null;
        }
    }

    /**
     * Partículas só no cliente (não passam pela rede). Fase 1: cinza subindo devagar.
     * Fase 2: o vazio do peito puxa partículas para dentro (PORTAL já viaja de volta ao ponto de origem).
     */
    private void spawnAmbientParticles() {
        if (this.isDeadOrDying()) {
            return;
        }
        float transform = this.getTransformProgress(this.tickCount);
        double yawRad = Math.toRadians(this.yBodyRot);
        double frontX = -Math.sin(yawRad) * 0.7D;
        double frontZ = Math.cos(yawRad) * 0.7D;
        double chestY = this.getY() + 2.75D + transform * 0.65D;
        if (transform > 0.3F) {
            for (int i = 0; i < 2; i++) {
                this.level().addParticle(ParticleTypes.PORTAL,
                        this.getX() + frontX, chestY, this.getZ() + frontZ,
                        (this.random.nextDouble() - 0.5D) * 3.0D,
                        (this.random.nextDouble() - 0.5D) * 3.0D,
                        (this.random.nextDouble() - 0.5D) * 3.0D);
            }
        } else if (this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.WHITE_ASH,
                    this.getRandomX(1.5D), this.getY() + this.random.nextDouble() * 4.0D, this.getRandomZ(1.5D),
                    0.0D, 0.02D, 0.0D);
        }
    }

    private void startCombatAnimation(AnimationState state, int durationTicks) {
        this.stopCombatAnimations();
        state.start(this.tickCount);
        this.activeCombatState = state;
        this.combatStartTick = this.tickCount;
        this.combatEndTick = this.tickCount + durationTicks;
    }

    /**
     * Peso (0 a 1) da animação de combate atual: sobe nos primeiros ticks e desce depois do fim.
     * ageInTicks já inclui o partialTick, então a mistura fica suave entre os quadros.
     */
    public float getCombatAnimationWeight(float ageInTicks) {
        if (this.activeCombatState == null) {
            return 0.0F;
        }
        if (this.activeCombatState == this.deathAnimationState) {
            return 1.0F;
        }
        float fadeIn = Math.min(1.0F, (ageInTicks - this.combatStartTick) / COMBAT_FADE_IN_TICKS);
        float fadeOut = 1.0F - Math.max(0.0F, (ageInTicks - this.combatEndTick) / COMBAT_FADE_OUT_TICKS);
        return Math.max(0.0F, Math.min(fadeIn, fadeOut));
    }

    // Tempos do storyboard da transformação (segundos da animação ENRAGE -> progresso 0..1)
    private static final float[][] TRANSFORM_BEATS = {
            {0.0F, 1.2F, 0.0F, 0.0F},    // silêncio
            {1.2F, 2.6F, 0.0F, 0.12F},   // fenda
            {2.6F, 4.0F, 0.12F, 0.35F},  // suspensão
            {4.0F, 5.2F, 0.35F, 0.8F},   // ruptura
            {5.2F, 6.6F, 0.8F, 1.0F}     // revelação
    };

    /**
     * Quanto o corpo já perdeu a forma (0 = fase 1, 1 = fase 2), usado pelo modelo v2.
     * Durante a animação de fúria segue o storyboard; depois fica em 1.
     */
    public float getTransformProgress(float ageInTicks) {
        if (this.getBossPhase() == BossPhase.PHASE_ONE) {
            return 0.0F;
        }
        if (this.activeCombatState != this.enrageAnimationState) {
            return 1.0F;
        }
        float seconds = (ageInTicks - this.combatStartTick) / 20.0F;
        for (float[] beat : TRANSFORM_BEATS) {
            if (seconds < beat[1]) {
                float x = Math.max(0.0F, Math.min(1.0F, (seconds - beat[0]) / (beat[1] - beat[0])));
                float eased = x * x * (3.0F - 2.0F * x);
                return beat[2] + (beat[3] - beat[2]) * eased;
            }
        }
        return 1.0F;
    }

    public float getIdleAnimationWeight(float ageInTicks) {
        return 1.0F - this.getCombatAnimationWeight(ageInTicks);
    }

    /**
     * Chamado no SERVIDOR: avisa todos os clientes que estão vendo o boss para tocarem a animação.
     * broadcastEntityEvent envia um byte pela rede; o cliente recebe em handleEntityEvent().
     */
    public void playAnimation(BossAnimation animation) {
        if (!this.level().isClientSide()) {
            this.level().broadcastEntityEvent(this, animation.getEventId());
        }
    }

    /**
     * Chamado no CLIENTE quando chega um evento do servidor (Polimorfismo: @Override).
     * Se o código for uma das nossas animações, inicia o AnimationState certo;
     * senão repassa para o Minecraft (super) tratar os eventos dele, como a morte (3).
     */
    @Override
    public void handleEntityEvent(byte eventId) {
        BossAnimation animation = BossAnimation.fromEventId(eventId);
        if (animation == null) {
            if (eventId == EntityEvent.DEATH) {
                this.stopCombatAnimations();
                this.deathAnimationState.start(this.tickCount);
                this.activeCombatState = this.deathAnimationState;
            }
            super.handleEntityEvent(eventId);
            return;
        }

        AnimationState state = switch (animation) {
            case ATTACK -> this.attackAnimationState;
            case ATTACK_HELD -> this.attackHeldAnimationState;
            case SLAM -> this.slamAnimationState;
            case CAST -> this.castAnimationState;
            case ENRAGE -> this.enrageAnimationState;
            case TELEPORT -> this.teleportAnimationState;
        };
        this.startCombatAnimation(state, animation.getDurationTicks());
    }

    private void stopCombatAnimations() {
        this.attackAnimationState.stop();
        this.attackHeldAnimationState.stop();
        this.slamAnimationState.stop();
        this.castAnimationState.stop();
        this.enrageAnimationState.stop();
        this.teleportAnimationState.stop();
        this.activeCombatState = null;
    }

    /**
     * O Minecraft remove a entidade 20 ticks depois de morrer; aqui a morte dura 200 ticks (como o
     * Ender Dragon): o corpo sobe devagar, o cliente desenha os raios (deathTime), o xp sai em rajadas
     * e só no último tick o loot cai e a entidade some. Não chama super de propósito.
     */
    @Override
    protected void tickDeath() {
        ++this.deathTime; //roda nos dois lados: o cliente usa deathTime para desenhar os raios
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setDeltaMovement(Vec3.ZERO);

        if (this.level().isClientSide()) {
            return;
        }
        if (this.deathTime == 1) {
            this.deathStartPos = this.position(); //o loot cai aqui, no chão, e não no ponto final da subida
        }
        if (this.deathTime < DRAGON_DEATH_TICKS) {
            this.setPos(this.getX(), this.getY() + DEATH_RISE_PER_TICK, this.getZ());
        }
        if (this.deathTime == 1 && !this.isSilent()) {
            this.level().globalLevelEvent(DRAGON_DEATH_SOUND_EVENT, this.blockPosition(), 0);
        }
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (this.deathTime >= 180 && this.deathTime <= DRAGON_DEATH_TICKS) {
            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                    this.getX() + (this.random.nextFloat() - 0.5F) * 8.0F,
                    this.getY() + 2.0D + (this.random.nextFloat() - 0.5F) * 4.0F,
                    this.getZ() + (this.random.nextFloat() - 0.5F) * 8.0F,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        if (this.deathTime > 150 && this.deathTime % 5 == 0) {
            ExperienceOrb.award(serverLevel, this.position(), Mth.floor(BOSS_DEATH_XP * 0.08F));
        }
        if (this.deathTime == DRAGON_DEATH_TICKS) {
            ExperienceOrb.award(serverLevel, this.position(), Mth.floor(BOSS_DEATH_XP * 0.2F));
            this.dropAllDeathLootNow();
            this.level().broadcastEntityEvent(this, EntityEvent.POOF);
            this.remove(RemovalReason.KILLED);
        }
    }

    /** Guarda a fonte do dano e adia o loot: ele só cai no fim da morte longa (ver tickDeath). */
    @Override
    protected void dropAllDeathLoot(DamageSource damageSource) {
        this.deathSource = damageSource;
    }

    private void dropAllDeathLootNow() {
        super.dropAllDeathLoot(this.deathSource != null ? this.deathSource : this.damageSources().generic());
    }

    @Override
    protected void updateWalkAnimation(float partialTick) { //updateWalkAnimation = "atualizar animação de caminhada".
        float walkSpeed = (this.getPose() == Pose.STANDING) // STANDING = "em pé"
                ? Math.min(partialTick * 6.0F, 1.0F)
                : 0.0F;
        this.walkAnimation.update(walkSpeed, 0.2F);
    }

    @Override
    protected void customServerAiStep() {
        //! roda a cada tick exclusivamente no servidor. Aqui é onde a barra roxa de vida é recalculada
        //! (vida atual dividida pela vida máxima, dando um valor entre 0.0 e 1.0 para preencher a barra).
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.tickSummonDialogue();

        if (this.level() instanceof ServerLevel serverLevel) {//mantem a barreira ativa durante toda batalha
            this.spawnArenaBoundaryParticles(serverLevel);
        }

        //!Nesse método ele verifica a transição para o modo fúria
        //método executado 20x por seg, então só entra no if se ele tiver na fase 1.
        if (this.getHealth() <= this.getMaxHealth() * ENRAGED_HEALTH_THRESHOLD_RATIO && this.getBossPhase() == BossPhase.PHASE_ONE) {
            this.playAnimation(BossAnimation.ENRAGE); // transição de 6,6 s (YMA_PYTU_ENRAGE_V2)
            this.setBossPhase(BossPhase.ENRAGED); //Não precisei enviar os parâmetros, pois como o bossPhase é um enum, ele já tem a fase com os parâmetros definidos.
            this.enrageTransitionTicks = BossAnimation.ENRAGE.getDurationTicks();
            this.setAttacking(false);
            // Som da transição de fase, tocado junto com o início da animação ENRAGE
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.YMA_PYTU_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 3.0F, 1.0F);
        }

        // Se a fúria impediu o início do último suspiro no golpe, ele começa assim que a transição acabar
        if (this.canStartFinalStandIntro()) {
            this.startFinalStandIntro();
        }
        if (this.finalStandIntroTicks > 0) {
            this.tickFinalStandIntro();
        }
        if (this.finalStandStarted && this.level() instanceof ServerLevel serverLevel) {
            if (this.roamRestrictionPending && serverLevel.dimension() == Level.END) {
                this.restrictTo(DragonArenaFinalStandProcedure.findEggPos(serverLevel), ARENA_ROAM_RADIUS);
                this.roamRestrictionPending = false;
                this.resetTauntCooldown();
            }
            if (this.getBossPhase() != BossPhase.VULNERABLE && this.tickCount % BEAM_UPDATE_INTERVAL_TICKS == 0) {
                this.tickCrystalHeal(serverLevel);
            }
            if (this.isAlive() && serverLevel.dimension() == Level.END && --this.endermanPleaCooldownTicks <= 0) {
                DragonArenaFinalStandProcedure.endermanPlea(serverLevel, DragonArenaFinalStandProcedure.findEggPos(serverLevel));
                this.endermanPleaCooldownTicks = ENDERMAN_PLEA_MIN_TICKS
                        + this.getRandom().nextInt(ENDERMAN_PLEA_MAX_TICKS - ENDERMAN_PLEA_MIN_TICKS + 1);
            }
            if (this.isAlive() && !this.roamRestrictionPending && --this.tauntCooldownTicks <= 0) {
                this.sendTaunt(serverLevel, DragonArenaFinalStandProcedure.findEggPos(serverLevel), this.pickTauntIndex());
                this.resetTauntCooldown();
            }
        }

        if (this.stunTicks > 0) {
            this.tickStun();
        } else if (this.stunImmunityTicks > 0) {
            this.stunImmunityTicks--;
        }

        // Durante a transição ele fica parado: o silêncio antes da ruptura faz parte da luta
        if (this.enrageTransitionTicks > 0) {
            this.getNavigation().stop();
            int elapsedTicks = BossAnimation.ENRAGE.getDurationTicks() - this.enrageTransitionTicks;

            //! Efeito de Explosão no modo fúria, no tick da ruptura da animação (4,4 s)
            if (elapsedTicks == ENRAGE_RUPTURE_TICK && this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                ParticleTypes.PORTAL, // 1. O tipo da partícula (partículas roxas do portal)
                this.getX(),          // 2. Coordenada X (onde o Boss está)
                this.getY() + 1.5,    // 3. Coordenada Y (na altura do peito do Boss)
                this.getZ(),          // 4. Coordenada Z (onde o Boss está)
                50,                   // 5. Quantidade de partículas (uma explosão de 50)
                0.5, 0.5, 0.5,        // 6. Espalhamento (meio bloco para cada lado)
                0.1                   // 7. Velocidade em que elas voam
                );
                // Rugido grave na ruptura: marca o momento em que a fase 2 começa de verdade
                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.YMA_PYTU_ROAR.get(), SoundSource.HOSTILE, 3.0F, 0.8F);
            }

            if (--this.enrageTransitionTicks == 0) {
                // Fim da transição: só agora ele fica mais rápido
                this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(BASE_MOVEMENT_SPEED * BossPhase.ENRAGED.getSpeedMultiplier());
            }
        }
        // Parado numa cena: pulsa anéis de presas para deixar claro que é intencional e afastar os jogadores
        if (this.isPerformingScriptedSequence() && this.level() instanceof ServerLevel serverLevel) {
            if (--this.fangRingCooldownTicks <= 0) {
                DragonArenaFinalStandProcedure.spawnFangRing(serverLevel, this, FANG_INNER_RADIUS, FANG_INNER_COUNT, FANG_INNER_WARMUP_TICKS);
                DragonArenaFinalStandProcedure.spawnFangRing(serverLevel, this, FANG_OUTER_RADIUS, FANG_OUTER_COUNT, FANG_OUTER_WARMUP_TICKS);
                this.fangRingCooldownTicks = FANG_RING_INTERVAL_TICKS;
            }
        } else {
            this.fangRingCooldownTicks = 0;
        }
        // ! ENCAPSULAMENTO: não é possível ter setHealther pois efeitos temporários(muito usados no minecraft) deixariam a lógica do jogo muito bagunçada
        //this.getAttribute(Attributes.MOVEMENT_SPEED) retorna uma instância padrão que genrencia a velocidade desse monstro específico
        //setBaseValue: por padrão o minecraft já tem uma velocidade padrão dele, precisamos chamar o set pra isso
        //BossPhase.ENRAGED.getSpeedMultiplier() :pega o multiplicador
        //BossPhase: É uma tabela de consulta.
        //Attributes.MOVEMENT_SPEED: etiqueta que especidifa o que exatamente ele tá falando no jogo, que é a velocidade de andar
    }

    private void tickStun() {
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        if (this.stunTicks % STUN_PARTICLE_INTERVAL_TICKS == 0 && this.level() instanceof ServerLevel serverLevel) {
            for (int i = 0; i < STUN_RING_POINTS; i++) {
                double angle = 2.0D * Math.PI * i / STUN_RING_POINTS;
                serverLevel.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX() + Math.cos(angle) * STUN_RING_RADIUS,
                        this.getY() + this.getBbHeight() * 0.5D, this.getZ() + Math.sin(angle) * STUN_RING_RADIUS,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            serverLevel.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + this.getBbHeight(), this.getZ(),
                    4, 0.5D, 0.3D, 0.5D, 0.02D);
        }
        if (--this.stunTicks == 0) {
            this.stunImmunityTicks = STUN_IMMUNITY_TICKS;
        }
    }

    /** Inicia as 4 falas hostis de invocação (uma a cada 2 s); não bloqueia a IA do boss. */
    public void startSummonDialogue() {
        this.summonDialogueTicks = 0;
    }

    private void tickSummonDialogue() {
        if (this.summonDialogueTicks < 0 || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (this.summonDialogueTicks % SUMMON_DIALOGUE_INTERVAL_TICKS == 0) {
            int line = this.summonDialogueTicks / SUMMON_DIALOGUE_INTERVAL_TICKS;
            Component message = Component.literal("<Yma-Pytũ> ").withStyle(ChatFormatting.DARK_PURPLE)
                    .append(Component.literal(SUMMON_DIALOGUE[line]).withStyle(ChatFormatting.LIGHT_PURPLE));
            DragonArenaFinalStandProcedure.sendChatNear(serverLevel, this, message);
            if (line == SUMMON_DIALOGUE.length - 1) {
                // Última fala da invocação: o rugido anuncia que a luta começou
                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.YMA_PYTU_ROAR.get(), SoundSource.HOSTILE, 3.0F, 1.0F);
                this.summonDialogueTicks = -1;
                return;
            }
        }
        this.summonDialogueTicks++;
    }

    /** true se um Olho do Fim pode paralisar o boss agora (vivo, sem paralisia, sem imunidade e fora de cenas). */
    public boolean canBeStunned() {
        return this.isAlive() && !this.isDeadOrDying() && this.stunTicks == 0 && this.stunImmunityTicks == 0
                && !this.isPerformingScriptedSequence();
    }

    /** Paralisa o boss por STUN_DURATION_TICKS; ele grita e cancela o que estava fazendo. */
    public void stun(ServerLevel serverLevel) {
        this.stunTicks = STUN_DURATION_TICKS;
        this.getNavigation().stop();
        this.setAttacking(false);
        Component message = Component.literal("<Yma-Pytũ> ").withStyle(ChatFormatting.DARK_PURPLE)
                .append(Component.literal("Você me paralisou!!!").withStyle(ChatFormatting.LIGHT_PURPLE));
        DragonArenaFinalStandProcedure.sendChatNear(serverLevel, this, message);
    }

    public boolean isStunned() {
        return this.stunTicks > 0;
    }

    public boolean isFinalStandStarted() {
        return this.finalStandStarted;
    }

    /**
     * Antes do último suspiro o golpe nunca leva o boss abaixo de FINAL_STAND_HEALTH
     * (a armadura só reduz mais o dano, então ele não morre neste golpe).
     * Dano que ignora invulnerabilidade (/kill, vazio) não é travado.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.finalStandIntroTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false; //invulnerável durante a cena
        }
        boolean inEnd = !this.level().isClientSide() && this.level().dimension() == Level.END;
        if (inEnd && !this.finalStandStarted && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.getHealth() - amount <= FINAL_STAND_HEALTH) {
            amount = Math.max(0.0F, this.getHealth() - FINAL_STAND_HEALTH);
        }
        boolean hurt = super.hurt(source, amount);
        if (this.canStartFinalStandIntro()) {
            this.startFinalStandIntro();
        }
        return hurt;
    }

    private boolean canStartFinalStandIntro() {
        return !this.finalStandStarted && this.finalStandIntroTicks == 0 && !this.isEnrageTransitioning()
                && this.getHealth() <= FINAL_STAND_HEALTH
                && !this.level().isClientSide() && this.level().dimension() == Level.END;
    }

    /** Começa a cena: o boss fala e para; só no fim dela a arena do trono é montada. */
    private void startFinalStandIntro() {
        this.finalStandIntroTicks = FINAL_STAND_INTRO_TICKS;
        this.getNavigation().stop();
        this.setAttacking(false);
        if (this.level() instanceof ServerLevel serverLevel) {
            this.sendIntroLine(serverLevel, 0);
            this.introPodiumTop = DragonArenaFinalStandProcedure.findEggPos(serverLevel);
            this.dragonArenaFloorY = DragonArenaFinalStandProcedure.computeDragonArenaFloorY(serverLevel, this.introPodiumTop);
            this.arenaBuildNextX = -DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS;
        }
    }

    /** Sobe algumas fatias da arena por tick durante a cena, para não travar o servidor. */
    private void buildArenaSlices(ServerLevel serverLevel, int count) {
        if (this.introPodiumTop == null || this.dragonArenaFloorY == null) {
            return;
        }
        for (int i = 0; i < count && this.arenaBuildNextX <= DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS; i++) {
            DragonArenaFinalStandProcedure.buildDragonArenaSlice(serverLevel, this.introPodiumTop, this.dragonArenaFloorY, this.arenaBuildNextX);
            this.arenaBuildNextX++;
        }
    }

    private void tickFinalStandIntro() {
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        int elapsed = FINAL_STAND_INTRO_TICKS - this.finalStandIntroTicks;
        if (this.level() instanceof ServerLevel serverLevel) {
            if (elapsed % INTRO_PARTICLE_INTERVAL_TICKS == 0) {
                serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 1.5D, this.getZ(),
                        30, 0.8D, 1.2D, 0.8D, 0.1D);
            }
            this.buildArenaSlices(serverLevel, ARENA_BUILD_SLICES_PER_TICK);
            if (elapsed == INTRO_SHOCKWAVE_TICK) {
                this.sendIntroLine(serverLevel, 1);
                DragonArenaFinalStandProcedure.shockwavePush(serverLevel, this);
            } else if (elapsed == INTRO_LINE_2_TICK) {
                this.sendIntroLine(serverLevel, 2);
            } else if (elapsed == INTRO_LINE_3_TICK) {
                this.sendIntroLine(serverLevel, 3);
            }
        }
        if (--this.finalStandIntroTicks == 0) {
            this.startFinalStand();
        }
    }

    private void sendIntroLine(ServerLevel serverLevel, int index) {
        Component message = Component.literal("<Yma-Pytũ> ").withStyle(ChatFormatting.DARK_PURPLE)
                .append(Component.literal(FINAL_STAND_INTRO_LINES[index]).withStyle(ChatFormatting.LIGHT_PURPLE));
        DragonArenaFinalStandProcedure.sendChatNear(serverLevel, this, message);
    }

    /** Leva o boss e os jogadores próximos ao pódio do dragão, quebra o portal e renasce os cristais. */
    private void startFinalStand() {
        if (!(this.level() instanceof ServerLevel serverLevel) || serverLevel.dimension() != Level.END) {
            return;
        }
        BlockPos podiumTop = DragonArenaFinalStandProcedure.findEggPos(serverLevel);
        List<ServerPlayer> players = DragonArenaFinalStandProcedure.findPlayersNear(serverLevel, this.blockPosition());

        if (this.dragonArenaFloorY == null) { //cena recomeçada após reinício do servidor: nada foi calculado
            this.dragonArenaFloorY = DragonArenaFinalStandProcedure.computeDragonArenaFloorY(serverLevel, podiumTop);
            this.arenaBuildNextX = -DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS;
        }
        this.introPodiumTop = podiumTop;
        this.buildArenaSlices(serverLevel, Integer.MAX_VALUE); //fatias que faltam, antes de teleportar: os jogadores pousam no piso novo
        DragonArenaFinalStandProcedure.finishDragonArena(serverLevel, podiumTop, this.dragonArenaFloorY);
        if (this.sanctuaryArenaCenter != null) { //a arena velha só cai agora (a onda de choque a usou como parede), poupando o que pertence à arena nova
            SanctuaryArenaBuilderProcedure.dismantleCircularSanctuaryArena(serverLevel, this.sanctuaryArenaCenter, podiumTop, DragonArenaFinalStandProcedure.DRAGON_ARENA_RADIUS);
            this.sanctuaryArenaCenter = null;
        }

        this.getNavigation().stop();
        DragonArenaFinalStandProcedure.playTeleportEffects(serverLevel, this.getX(), this.getY(), this.getZ());
        this.moveTo(podiumTop.getX() + 0.5D, podiumTop.getY(), podiumTop.getZ() + 0.5D, this.getYRot(), this.getXRot());
        DragonArenaFinalStandProcedure.playTeleportEffects(serverLevel, this.getX(), this.getY(), this.getZ());

        DragonArenaFinalStandProcedure.teleportPlayersAround(serverLevel, players, podiumTop, this);
        this.removedPortalBlocks = DragonArenaFinalStandProcedure.breakExitPortal(serverLevel, podiumTop);
        DragonArenaFinalStandProcedure.respawnCrystals(serverLevel, this.headBeamTarget());

        DragonArenaFinalStandProcedure.sendTitle(serverLevel, podiumTop,
                Component.literal("Os Cristais do Fim despertaram!"),
                Component.literal("Destrua os cristais: eles curam Yma-Pytũ"));
        DragonArenaFinalStandProcedure.sendChat(serverLevel, podiumTop,
                Component.literal("§5O portal se fechou. Ninguém escapa enquanto Yma-Pytũ viver."));
        DragonArenaFinalStandProcedure.spawnCaptiveEndermen(serverLevel, podiumTop);
        this.endermanPleaCooldownTicks = ENDERMAN_PLEA_INITIAL_TICKS;
        this.finalStandStarted = true;
        this.restrictTo(podiumTop, ARENA_ROAM_RADIUS);
        this.lastTauntIndex = 0;
        this.sendTaunt(serverLevel, podiumTop, 0);
        this.resetTauntCooldown();
    }

    /** Bloco logo acima da cabeça: o EndCrystalRenderer desenha o raio até o centro do bloco alvo. */
    private BlockPos headBeamTarget() {
        return BlockPos.containing(this.getX(), this.getY() + this.getBbHeight() + BEAM_HEAD_OFFSET, this.getZ());
    }

    private void resetTauntCooldown() {
        this.tauntCooldownTicks = TAUNT_MIN_TICKS + this.getRandom().nextInt(TAUNT_MAX_TICKS - TAUNT_MIN_TICKS + 1);
    }

    /** Sorteia uma provocação diferente da última dita. */
    private int pickTauntIndex() {
        int index = this.getRandom().nextInt(TAUNTS.size() - 1);
        if (index >= this.lastTauntIndex) {
            index++;
        }
        this.lastTauntIndex = index;
        return index;
    }

    private void sendTaunt(ServerLevel serverLevel, BlockPos podiumTop, int index) {
        Component message = Component.literal("<Yma-Pytũ> ").withStyle(ChatFormatting.DARK_PURPLE)
                .append(Component.literal(TAUNTS.get(index)).withStyle(ChatFormatting.LIGHT_PURPLE));
        DragonArenaFinalStandProcedure.sendChat(serverLevel, podiumTop, message);
    }

    /** A cada 5 ticks os raios seguem o boss; a cada segundo os cristais curam; sem cristais ele fica vulnerável. */
    private void tickCrystalHeal(ServerLevel serverLevel) {
        BlockPos podiumTop = DragonArenaFinalStandProcedure.findEggPos(serverLevel);
        List<EndCrystal> crystals = DragonArenaFinalStandProcedure.findCrystals(serverLevel, podiumTop);
        BlockPos beamTarget = this.headBeamTarget();
        for (EndCrystal crystal : crystals) {
            if (!beamTarget.equals(crystal.getBeamTarget())) {
                crystal.setBeamTarget(beamTarget);
            }
        }
        if (crystals.isEmpty()) {
            this.setBossPhase(BossPhase.VULNERABLE);
            DragonArenaFinalStandProcedure.sendTitle(serverLevel, podiumTop,
                    Component.literal("Os cristais caíram!"),
                    Component.literal("Yma-Pytũ está enfraquecido"));
            return;
        }
        if (this.tickCount % CRYSTAL_HEAL_INTERVAL_TICKS != 0) {
            return;
        }
        float healLimit = this.getMaxHealth() * ENRAGED_HEALTH_THRESHOLD_RATIO;
        float healed = Math.min(this.getHealth() + crystals.size() * CRYSTAL_HEAL_PER_SECOND, healLimit);
        if (healed > this.getHealth()) {
            this.setHealth(healed);
        }
    }

    /** Ao sumir de vez (morte ou remoção), o portal de saída do End se reabre. */
    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide() && reason.shouldDestroy() && !this.removedPortalBlocks.isEmpty()
                && this.level() instanceof ServerLevel serverLevel) {
            DragonArenaFinalStandProcedure.restoreExitPortal(serverLevel, this.removedPortalBlocks);
            this.removedPortalBlocks.clear();
            DragonArenaFinalStandProcedure.sendChat(serverLevel, DragonArenaFinalStandProcedure.findEggPos(serverLevel),
                    Component.literal("§dO portal do End se reabriu."));
        }
        if (!this.level().isClientSide() && reason.shouldDestroy() && this.dragonArenaFloorY != null
                && this.level() instanceof ServerLevel serverLevel) {
            DragonArenaFinalStandProcedure.dismantleDragonArena(serverLevel, DragonArenaFinalStandProcedure.findEggPos(serverLevel), this.dragonArenaFloorY);
            DragonArenaFinalStandProcedure.discardCaptiveEndermen(serverLevel, DragonArenaFinalStandProcedure.findEggPos(serverLevel));
            this.dragonArenaFloorY = null;
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossPhase", this.getBossPhase().getPhaseId());
        tag.putBoolean("FinalStandStarted", this.finalStandStarted);
        tag.putLongArray("RemovedPortal", this.removedPortalBlocks.stream().mapToLong(BlockPos::asLong).toArray());
        if (this.dragonArenaFloorY != null) {
            tag.putInt("DragonArenaFloorY", this.dragonArenaFloorY);
        }
        if (this.sanctuaryArenaCenter != null) {
            tag.putLong("SanctuaryArenaCenter", this.sanctuaryArenaCenter.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        try {
            this.setBossPhase(BossPhase.fromId(tag.getInt("BossPhase")));
        } catch (InvalidBossPhaseException exception) {
            PrimordialNightMod.LOGGER.error("Falha ao ler a fase salva do boss, usando PHASE_ONE: {}", exception.getMessage());
            this.setBossPhase(BossPhase.PHASE_ONE);
        }
        if (this.getBossPhase() != BossPhase.PHASE_ONE) {
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(BASE_MOVEMENT_SPEED * BossPhase.ENRAGED.getSpeedMultiplier());
        }
        this.finalStandStarted = tag.getBoolean("FinalStandStarted");
        this.dragonArenaFloorY = tag.contains("DragonArenaFloorY") ? tag.getInt("DragonArenaFloorY") : null;
        this.sanctuaryArenaCenter = tag.contains("SanctuaryArenaCenter") ? BlockPos.of(tag.getLong("SanctuaryArenaCenter")) : null;
        this.roamRestrictionPending = this.finalStandStarted; //achar o pódio mexe no mundo: fica para o primeiro tick de servidor
        this.removedPortalBlocks = new ArrayList<>();
        for (long packed : tag.getLongArray("RemovedPortal")) {
            this.removedPortalBlocks.add(BlockPos.of(packed));
        }
    }

    /** true enquanto a animação de transição para a fase 2 toca (o boss não ataca nem anda). */
    public boolean isEnrageTransitioning() {
        return this.enrageTransitionTicks > 0;
    }

    /** true durante a transição de fúria ou a cena do último suspiro (nada de ataque nem teleporte). */
    public boolean isPerformingScriptedSequence() {
        return this.isEnrageTransitioning() || this.finalStandIntroTicks > 0;
    }

    /** true quando o boss não pode atacar nem teleportar: em cena ou paralisado (a paralisia não o torna invulnerável). */
    public boolean isActionLocked() {
        return this.isPerformingScriptedSequence() || this.isStunned();
    }

    //Aqui estamos definindo o círculo da arena de Luta ao redor do Boss
    private void spawnArenaBoundaryParticles(ServerLevel serverLevel){
        //o boss só solt apartículas a cada 10 ticks pra economizar desempenho
        if(this.tickCount%10!=0){ //tickCount é o contador de vida padrão do jogo
            return;
        }

        final double  ARENA_BARRIER_RADIUS = 16.0;
        final int PARTICLE_COUNT = 24; // Quantos pontos ao redor do círculo

        for(int i = 0; i < PARTICLE_COUNT; i++){
            double angle = (2 * Math.PI / PARTICLE_COUNT) * i;
            double offsetX = Math.cos(angle) * ARENA_BARRIER_RADIUS;
            double offsetZ = Math.sin(angle) * ARENA_BARRIER_RADIUS;

            serverLevel.sendParticles(
                ParticleTypes.WITCH, // partícula de magia roxa (padrão)
                this.getX() + offsetX,
                this.getY() + 0.5,
            this.getZ() + offsetZ,
            1, 0.0, 0.0, 0.0, 0.0
            );
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer serverPlayer) {
        super.startSeenByPlayer(serverPlayer); //startSeenByPlayer = "começou a ser visto pelo jogador".
        this.bossEvent.addPlayer(serverPlayer); //addPlayer / removePlayer = adicionar ou remover jogador da lista de observadores da barra.
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer serverPlayer) { //stopSeenByPlayer = "parou de ser visto pelo jogador".
        super.stopSeenByPlayer(serverPlayer);
        this.bossEvent.removePlayer(serverPlayer);

//! o método nativo no mine já faz todo esse trabalho de calcular distância e lógica técnica, mas nossa função é  avisar ao bossEvent pra adicionar visualização ao jogador ou não
    }

    /**
     * Loot no ponto onde o boss morreu (antes da subida), brilhando e com vida estendida. O item dá um
     * pulinho e cai com gravidade normal; só sem chão embaixo (void) ele fica flutuando para não se perder
     * (inspirado em AlexsMobs EntityVoidWorm.java). No End o loot é afastado do pódio.
     */
    @Override
    public ItemEntity spawnAtLocation(ItemStack stack) {
        ItemEntity itemEntity = super.spawnAtLocation(stack, 0.0F);
        if (itemEntity != null) {
            if (this.deathStartPos != null) {
                itemEntity.setPos(this.computeDropPos(this.deathStartPos.add(0.0D, 0.5D, 0.0D)));
            }
            boolean semChao = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING,
                    Mth.floor(itemEntity.getX()), Mth.floor(itemEntity.getZ())) <= this.level().getMinBuildHeight();
            if (semChao) {
                itemEntity.setNoGravity(true);
                itemEntity.setDeltaMovement(Vec3.ZERO);
            } else {
                itemEntity.setNoGravity(false);
                itemEntity.setDeltaMovement(new Vec3(0.0D, DROP_POP_SPEED, 0.0D));
            }
            itemEntity.setGlowingTag(true);
            itemEntity.setExtendedLifetime();
        }
        return itemEntity;
    }

    /** No End, empurra o ponto do drop para fora do raio do pódio, rente ao chão. */
    private Vec3 computeDropPos(Vec3 dropPos) {
        if (!(this.level() instanceof ServerLevel serverLevel) || serverLevel.dimension() != Level.END) {
            return dropPos;
        }
        BlockPos podium = DragonArenaFinalStandProcedure.findEggPos(serverLevel);
        double dx = dropPos.x - (podium.getX() + 0.5D);
        double dz = dropPos.z - (podium.getZ() + 0.5D);
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist >= DROP_PODIUM_MIN_DISTANCE) {
            return dropPos;
        }
        double nx = dist < 1.0E-4D ? 1.0D : dx / dist;
        double nz = dist < 1.0E-4D ? 0.0D : dz / dist;
        double x = podium.getX() + 0.5D + nx * DROP_PODIUM_MIN_DISTANCE;
        double z = podium.getZ() + 0.5D + nz * DROP_PODIUM_MIN_DISTANCE;
        double y = serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 0.5D;
        return new Vec3(x, y, z);
    }

    public void setAttacking(boolean attacking) {
        this.entityData.set(ATTACKING, attacking);
    }

    public boolean isAttacking() {
        return this.entityData.get(ATTACKING);
    }

    /**
     * Graceful Degradation: se o id de fase vier inválido, o erro é capturado pelo try/catch,
     * registrado no log e o boss continua na PHASE_ONE para a luta seguir sem fechar o jogo.
     */
    public BossPhase getBossPhase() {
        int phaseId = this.entityData.get(DATA_PHASE);
        try {
            return BossPhase.fromId(phaseId);
        } catch (InvalidBossPhaseException exception) {
            PrimordialNightMod.LOGGER.error("Falha ao ler a fase do boss, usando PHASE_ONE: {}", exception.getMessage());
            return BossPhase.PHASE_ONE;
        }
    }

    public void setBossPhase(BossPhase newPhase) {
        this.entityData.set(DATA_PHASE, newPhase.getPhaseId()); //mudou os dados da fase anterior para a próxima que foi enviada como parâmetro e está salva em BossPhase.
        this.bossEvent.setDarkenScreen(newPhase.shouldDarkenSky());
    }
}


//! Resumo do ciclo de luta (implementado em customServerAiStep() e spawnArenaBoundaryParticles())
/*-Barreira da Arena: a chamada this.spawnArenaBoundaryParticles(serverLevel) fica fora do if, então a barreira roda durante toda a luta.
-Método Auxiliar spawnArenaBoundaryParticles: cálculo trigonométrico (2𝜋/24) com Math.cos e Math.sin, raio de 16 blocos e proteção de desempenho com tickCount % 10 != 0.
-Máquina de Estados e Fúria: condição estrita checando a proporção de vida e BossPhase.PHASE_ONE.
-Ajuste Dinâmico de Velocidade: atualização no Attributes.MOVEMENT_SPEED usando o multiplicador encapsulado do Enum.
-Efeito Visual da Fúria: disparo das partículas de portal na altura do peito do Boss (𝑌+1.5).
*/

//! Graceful Degradation e tolerância a falhas (implementado em getBossPhase() e InvalidBossPhaseException)
/*
Criamos uma exceção personalizada que herda de Exception (exceção verificada, "checked").
Com Exception o compilador obriga a tratar o erro (try/catch ou throws); com RuntimeException
esse tratamento não seria obrigatório e uma falha não tratada derrubaria o jogo.
Por isso usamos um bloco try/catch: se o fromId lançar a exceção, o erro é capturado antes
de derrubar o jogo, a falha é registrada no log e o boss continua no PHASE_ONE para a luta seguir.
*/
