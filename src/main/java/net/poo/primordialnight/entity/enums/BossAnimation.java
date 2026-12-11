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
    ATTACK((byte) 70),
    SLAM((byte) 71),
    CAST((byte) 72),
    ENRAGE((byte) 73);

    private final byte eventId;

    BossAnimation(byte eventId) {
        this.eventId = eventId;
    }

    public byte getEventId() {
        return this.eventId;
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
