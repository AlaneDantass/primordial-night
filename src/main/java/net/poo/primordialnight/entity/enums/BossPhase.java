package net.poo.primordialnight.entity.enums;

import net.poo.primordialnight.entity.exceptions.InvalidBossPhaseException;

/**
 * Typed Enum representing the combat state machine of Yma-Pytu (The First Night).
 * Eliminates magic numbers when checking boss health thresholds and phase transitions.
 *
 * Responsible: Dev 1
 * OOP Concepts: Typed Enums with encapsulated attributes and methods.
 * Reference:
 * - Yma-Pytu, A Primeira Noite.pdf (Section 2.D)
 * - Plano_de_Trabalho_Boss_POO.pdf (Section 3 - Enums Tipados)
 * - GUIA_BOAS_PRATICAS_ROMHENRI.md (Section 5.7 - Enums inside enums/ package)
 */
public enum BossPhase {
    //! EXPLICAÇÃO:
    /*Cada fase é uma constante do enum com os seus próprios dados (id, multiplicador de velocidade e se o céu escurece).
    Os campos são private final e só podem ser lidos pelos getters, então nenhuma outra classe consegue mudar a fase
    "por dentro" (encapsulamento). O método estático fromId(int id) converte o número salvo/sincronizado de volta para a fase.*/

    // Fase 1 (100% a 50% da vida): "O Peso do Silêncio".
    PHASE_ONE(0, 1.0F, false),

    // Fase 2 (abaixo de 50% da vida): "O Colapso Primordial". O céu escurece e ele fica 35% mais rápido.
    ENRAGED(1, 1.35F, true),

    // Último suspiro sem nenhum cristal vivo: os cristais param de curá-lo e o dano que ele causa cai pela metade (ver ModEvents.onLivingHurt).
    VULNERABLE(2, 0.75F, true);

    private final int phaseId;
    private final float speedMultiplier;
    private final boolean shouldDarkenSky;

    //Construtor do ENUM
    BossPhase(int phaseId, float speedMultiplier, boolean shouldDarkenSky) {
        this.phaseId = phaseId;
        this.speedMultiplier = speedMultiplier;
        this.shouldDarkenSky = shouldDarkenSky;
    }
 
    public int getPhaseId() {
        return this.phaseId;
    }

    public float getSpeedMultiplier() {
        return this.speedMultiplier;
    }

    public boolean shouldDarkenSky() {
        return this.shouldDarkenSky;
    }

    /**
     * Converte o id recebido pelo SynchedEntityData de volta para a constante do enum.
     *
     * @throws InvalidBossPhaseException se o id não corresponder a nenhuma fase
     *         (pacote corrompido ou versões diferentes do mod entre cliente e servidor).
     *         Quem chama é obrigado a tratar: veja YmaPytuBossEntity.getBossPhase().
     */
    public static BossPhase fromId(int id) throws InvalidBossPhaseException {
        for (BossPhase phase : values()) {
            if (phase.phaseId == id) {
                return phase;
            }
        }
        throw new InvalidBossPhaseException(id);
    }
}
