package net.poo.primordialnight.entity.exceptions;

/**
 * Exceção verificada (checked) lançada quando um id de fase recebido pela rede
 * não corresponde a nenhuma constante de {@link net.poo.primordialnight.entity.enums.BossPhase}.
 *
 * Por herdar de Exception (e não de RuntimeException), o compilador obriga quem chama
 * BossPhase.fromId() a tratar o erro com try/catch ou a repassá-lo com throws.
 * Assim nenhuma falha de sincronização entre servidor e cliente derruba o jogo sem tratamento.
 *
 * Responsible: Dev 1
 * OOP Concepts: Herança (extends Exception) e tratamento de exceções personalizadas.
 */
public class InvalidBossPhaseException extends Exception {

    private final int invalidPhaseId;

    public InvalidBossPhaseException(int invalidPhaseId) {
        super("Id de fase inválido para o Ymã-Pytũ: " + invalidPhaseId);
        this.invalidPhaseId = invalidPhaseId;
    }

    public int getInvalidPhaseId() {
        return this.invalidPhaseId;
    }
}
