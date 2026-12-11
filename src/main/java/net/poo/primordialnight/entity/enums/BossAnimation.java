package net.poo.primordialnight.entity.enums;

/**
 * Animações do Ymã-Pytũ que o servidor manda o cliente tocar.
 * Cada constante guarda o "código de evento" (byte) enviado por Level.broadcastEntityEvent();
 * no cliente, YmaPytuBossEntity.handleEntityEvent() traduz o código de volta para a animação.
 *
 * Os códigos começam em 70 para não colidir com os eventos do próprio Minecraft (0 a 63).
 *
 * Responsible: Dev 1 / Dev 3
 * OOP Concepts: Enum tipado com atributo encapsulado (elimina números mágicos na comunicação servidor-cliente).
 */
public enum BossAnimation {
    // código do evento, duração da animação em ticks (20 ticks = 1 s)
    ATTACK((byte) 70, 38),
    SLAM((byte) 71, 52),
    CAST((byte) 72, 36),
    ENRAGE((byte) 73, 132),
    ATTACK_HELD((byte) 74, 54),
    TELEPORT((byte) 75, 22);

    private final byte eventId;
    private final int durationTicks;

    BossAnimation(byte eventId, int durationTicks) {
        this.eventId = eventId;
        this.durationTicks = durationTicks;
    }

    public byte getEventId() {
        return this.eventId;
    }

    /** Quanto tempo a animação dura; depois disso o cliente a desliga suavemente e volta ao IDLE. */
    public int getDurationTicks() {
        return this.durationTicks;
    }

    /**
     * Devolve a animação ligada ao código, ou null se o código não for nosso
     * (aí o evento é repassado para o Minecraft tratar normalmente).
     */
    public static BossAnimation fromEventId(byte eventId) {
        for (BossAnimation animation : values()) {
            if (animation.eventId == eventId) {
                return animation;
            }
        }
        return null;
    }
}
