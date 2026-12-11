package net.poo.primordialnight.procedures.exceptions;

/**
 * Exceção verificada (checked) lançada pelo TotemStructureValidator quando o Totem em "T"
 * montado sobre o Altar de Pytũ está incompleto ou usa blocos errados.
 *
 * A mensagem já vem escrita para o jogador, dizendo exatamente qual parte do Totem está errada.
 * Por herdar de Exception, o compilador obriga o ModEvents a tratar o erro com try/catch.
 *
 * Responsible: Dev 4
 * OOP Concepts: Herança (extends Exception) e tratamento de exceções personalizadas.
 */
public class InvalidTotemStructureException extends Exception {

    public InvalidTotemStructureException(String playerMessage) {
        super(playerMessage);
    }
}
