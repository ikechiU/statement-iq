package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What a statement says, before anything is worked out from it. The totals are
 * the ones the bank printed, or null where it prints none.
 */
public record Statement(String bank, Account account, LocalDate from, LocalDate to, BigDecimal opening, BigDecimal closing, BigDecimal totalOut,
		BigDecimal totalIn, List<Transaction> transactions) {

	/** On a credit card, balances are negative when money is owed. */
	public enum Account {

		CHEQUING, CREDIT_CARD

	}

	/** Whether every printed balance follows from the one before it, and the bank's own totals agree. */
	public boolean balances() {
		BigDecimal balance = opening;
		BigDecimal out = BigDecimal.ZERO;
		BigDecimal in = BigDecimal.ZERO;
		for (Transaction transaction : transactions) {
			balance = balance.add(transaction.amount());
			if (transaction.balance() != null && balance.compareTo(transaction.balance()) != 0) {
				return false;
			}
			if (transaction.amount().signum() < 0) {
				out = out.subtract(transaction.amount());
			}
			else {
				in = in.add(transaction.amount());
			}
		}
		return balance.compareTo(closing) == 0 && (totalOut == null || out.compareTo(totalOut) == 0)
				&& (totalIn == null || in.compareTo(totalIn) == 0);
	}

}
