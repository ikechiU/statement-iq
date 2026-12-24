package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.util.List;

/**
 * Whether the owner of some statements can afford more. Amounts are for an average month.
 *
 * @param score 0 to 100, or null when no income was found to compare anything with
 * @param reasons what took points off the score; 100 less their points is the score, never below 0
 * @param notes what the reader should know before trusting the score
 */
public record Assessment(BigDecimal income, BigDecimal spending, BigDecimal debtPayments, BigDecimal cardDebt,
		Integer score, List<Reason> reasons, List<String> notes) {

	public record Reason(String text, int points) {
	}

	public String band() {
		if (score == null) {
			return "Not enough to score";
		}
		return score >= 80 ? "Comfortable" : score >= 60 ? "Manageable" : score >= 40 ? "Tight" : "Strained";
	}

}
