package net.poo.primordialnight.entity.custom;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.poo.primordialnight.entity.ai.goal.TeleportBehindTargetGoal;
import net.poo.primordialnight.entity.ai.goal.YmaPytuAttackGoal;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.enums.BossAnimation;
import net.poo.primordialnight.entity.enums.BossPhase;
import net.poo.primordialnight.entity.exceptions.InvalidBossPhaseException;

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

    // Duração da morte em ticks: igual à animação YMA_PYTU_DEATH (2.0s) para ela tocar inteira
    private static final int DEATH_ANIMATION_TICKS = 40;

    // Estados de animação (só usados no cliente). O YmaPytuModel lê cada um e toca a animação do Blockbench.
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

    //
    //
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.primordialnight.yma_pytu_boss"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_10
    );
//=================================================================================================================================================================
    //CONSTRUTOR Do BOSS
    public YmaPytuBossEntity(EntityType<? extends Monster> entityType, Level level) { //padrão: toda entidade precisa de um tipo e nível ao nascr
        super(entityType, level); //chama o construtor da classe Monster
        this.xpReward = 250; //ao morrer, ele dará 250 pontos de experiência (xp).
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
    
    //*!=================================KALEBE ESPECIFICA MELHOR==========================================================================
    //essa parte éuma arquitetura nativa para mods do mine

    @Override
    protected void registerGoals() { //quantifica a prioridade do cérebro do boss (goal=meta/objetivo)
        this.goalSelector.addGoal(0, new FloatGoal(this)); //boair na água caso caia
        // O teleporte vem antes do ataque: os dois usam os controles de movimento, e com o ataque na frente
        // o teleporte nunca começava. Ele só dispara quando o alvo está a 12+ blocos e nenhum ataque está em preparo.
        this.goalSelector.addGoal(1, new TeleportBehindTargetGoal(this)); // teleportar indo atrás do alvo
        this.goalSelector.addGoal(2, new YmaPytuAttackGoal(this, 1.0D, true)); //atacar o alvo
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F)); 
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this)); //olhar ao redor atoa, caso nada esteja acontecendo

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));  //revidar quem bateu nele
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true)); //procurar alvo mais próximo 
    }



    @Override
    public void tick() { //Tick = o "pulso cardíaco"
        super.tick();
        if (this.level().isClientSide()) { //verifica se está do lado do servidor, se sim, está rodano na máquina do jogador renderizando gráficos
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
        if (this.getBossPhase() != BossPhase.ENRAGED) {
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
     * O Minecraft remove a entidade 20 ticks depois de morrer. Esperamos 40 ticks
     * para a animação YMA_PYTU_DEATH (2s) terminar antes do corpo sumir.
     */
    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.deathTime >= DEATH_ANIMATION_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, EntityEvent.POOF);
            this.remove(RemovalReason.KILLED);
        }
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
            }

            if (--this.enrageTransitionTicks == 0) {
                // Fim da transição: só agora ele fica mais rápido
                this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(BASE_MOVEMENT_SPEED * BossPhase.ENRAGED.getSpeedMultiplier());
            }
        }
        // ! ENCAPSULAMENTO: não é possível ter setHealther pois efeitos temporários(muito usados no minecraft) deixariam a lógica do jogo muito bagunçada
        //this.getAttribute(Attributes.MOVEMENT_SPEED) retorna uma instância padrão que genrencia a velocidade desse monstro específico
        //setBaseValue: por padrão o minecraft já tem uma velocidade padrão dele, precisamos chamar o set pra isso
        //BossPhase.ENRAGED.getSpeedMultiplier() :pega o multiplicador
        //BossPhase: É uma tabela de consulta.
        //Attributes.MOVEMENT_SPEED: etiqueta que especidifa o que exatamente ele tá falando no jogo, que é a velocidade de andar
    }

    /** true enquanto a animação de transição para a fase 2 toca (o boss não ataca nem anda). */
    public boolean isEnrageTransitioning() {
        return this.enrageTransitionTicks > 0;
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
     * Void-safe Loot Drop (inspired by AlexsMobs EntityVoidWorm.java):
     * Ensures the dropped Voidblade floats and glows so it never falls into the End abyss.
     */

    @Override
    public ItemEntity spawnAtLocation(ItemStack stack) {
        ItemEntity itemEntity = super.spawnAtLocation(stack, 0.0F);
        if (itemEntity != null) {
            itemEntity.setNoGravity(true);
            // O jogo lança todo item com um impulso para cima; sem gravidade ele subiria ~10 blocos e ficaria fora de alcance
            itemEntity.setDeltaMovement(Vec3.ZERO);
            itemEntity.setGlowingTag(true);
            itemEntity.setExtendedLifetime();
        }
        return itemEntity;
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


//! CHECK LIST:
/*Barreira da Arena: Você moveu a chamada this.spawnArenaBoundaryParticles(serverLevel) para fora do if, garantindo que ela rode durante toda a luta!
-Método Auxiliar spawnArenaBoundaryParticles: Cálculo trigonométrico (2𝜋/24) com Math.cos e Math.sin, raio de 16 blocos e proteção de performance com tickCount % 10 != 0.
-Máquina de Estados e Fúria: Condição estrita checando proporção de vida e BossPhase.PHASE_ONE.
-Ajuste Dinâmico de Velocidade: Atualização no Attributes.MOVEMENT_SPEED usando o multiplicador encapsulado do Enum.
-Efeito Visual da Fúria: Disparo das partículas de portal na altura do peito do Boss (𝑌+1.5).
*/

//! Graceful Degradation e tolerância a falhas (implementado em getBossPhase() e InvalidBossPhaseException)
/*
Criamos uma exceção personalizada que herda de Exception (exceção verificada, "checked").
Com Exception o compilador obriga a tratar o erro (try/catch ou throws); com RuntimeException
esse tratamento não seria obrigatório e uma falha não tratada derrubaria o jogo.
Por isso usamos um bloco try/catch: se o fromId lançar a exceção, o erro é capturado antes
de derrubar o jogo, a falha é registrada no log e o boss continua no PHASE_ONE para a luta seguir.
*/
