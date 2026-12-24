package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A statement as the browser holds it. The server keeps nothing, so the browser sends it back, with any
 * categories its owner corrected, to have it assessed.
 */
public record StatementView(@NotNull @Size(max = 40) String bank, @NotNull Statement.Account account,
		@NotNull LocalDate from, @NotNull LocalDate to, @NotNull BigDecimal opening, @NotNull BigDecimal closing,
		@NotNull @Size(max = 2000) List<@NotNull @Valid Line> transactions) {

	public record Line(@NotNull LocalDate date, @NotNull @Size(max = 500) String kind,
			@NotNull @Size(max = 500) String details, @NotNull BigDecimal amount, BigDecimal balance,
			@NotNull Category category) {
	}

	/** Every day in the period is counted, so it has to be a sensible length. */
	@AssertTrue(message = "must be a period of up to a year")
	boolean isPeriodSensible() {
		return from == null || to == null || !to.isBefore(from) && ChronoUnit.DAYS.between(from, to) <= 366;
	}

	static StatementView of(Statement statement) {
		return new StatementView(statement.bank(), statement.account(), statement.from(), statement.to(),
				statement.opening(), statement.closing(),
				statement.transactions().stream()
						.map(line -> new Line(line.date(), line.kind(), line.details(), line.amount(), line.balance(),
								Categories.of(statement.account(), line)))
						.toList());
	}

	Assessor.Categorized categorized() {
		return new Assessor.Categorized(
				new Statement(bank, account, from, to, opening, closing, null, null,
						transactions.stream().map(line -> new Transaction(line.date(), line.kind(), line.details(),
								line.amount(), line.balance())).toList()),
				transactions.stream().map(Line::category).toList());
	}

}
