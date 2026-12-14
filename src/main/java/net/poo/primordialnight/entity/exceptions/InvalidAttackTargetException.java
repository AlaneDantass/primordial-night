package net.poo.primordialnight.entity.exceptions;

/**
 * Exceção verificada (checked) lançada quando um ataque especial chega no momento do impacto
 * e o alvo não é mais válido: morreu, foi removido do mundo ou mudou de dimensão durante o preparo.
 *
 * Por herdar de Exception (e não de RuntimeException), o compilador obriga quem chama
 * BossAttackAction.performAttack() a tratar o erro com try/catch ou a repassá-lo com throws.
 *
 * Responsible: Dev 2
 * OOP Concepts: Herança (extends Exception) e tratamento de exceções personalizadas.
 */
public class InvalidAttackTargetException extends Exception {

    private final String attackName;

    public InvalidAttackTargetException(String attackName, String reason) {
        super("Alvo inválido para o ataque " + attackName + ": " + reason);
        this.attackName = attackName;
    }

    public String getAttackName() {
        return this.attackName;
    }
}
