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
    /*
    Phase 1 (100% to 50% HP): "The Weight of Silence" (O Peso do Silencio).
     */
    PHASE_ONE(0, 1.0F, false),

    /**
    Estados PHASE_ONE, ENRAGED e VULNERABLE declarados e associados aos seus identificadores, multiplicadores e gatilhos de céu.
    Encapsulamento correto com campos private final.
    Getters públicos para expor os dados sem permitir mutação externa indevida.
    Método estático de conversão fromId(int id).
     */
    ENRAGED(1, 1.35F, true),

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
