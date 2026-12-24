package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One line of a statement. The amount is negative for money out. Where a bank does not separate the kind of
 * transaction from its details, the kind holds the whole description. The balance is
 * null where the bank prints none.
 */
public record Transaction(LocalDate date, String kind, String details, BigDecimal amount, BigDecimal balance) {
}
