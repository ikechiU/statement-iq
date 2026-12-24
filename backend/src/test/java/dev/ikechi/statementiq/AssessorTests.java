package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Statement.Account.CHEQUING;
import static dev.ikechi.statementiq.Statement.Account.CREDIT_CARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.ikechi.statementiq.Assessment.Reason;

/** Made-up people. A year of statements makes a month exactly a twelfth of the total. */
class AssessorTests {

	private static final LocalDate START = LocalDate.of(2025, 1, 1);

	@Test
	void aComfortableYearLosesNothing() {
		Assessment assessment = Assessor.assess(List.of(year("Scotiabank", CHEQUING, "0", "0",
				on(5, "Payroll dep.", "48000"), on(6, "Mortgage payment", "-18000"),
				on(7, "Internet Withdrawal to Tangerine Savings Account - 1", "-9000"))));

		assertMoney(4000, assessment.income());
		assertMoney(1500, assessment.spending());
		assertEquals(100, assessment.score());
		assertEquals("Comfortable", assessment.band());
		assertEquals(List.of(), assessment.reasons());
	}

	@Test
	void everyPointTakenOffHasAReason() {
		Assessment assessment = Assessor.assess(List.of(year("Scotiabank", CHEQUING, "0", "0",
				on(5, "Payroll dep.", "12000"), on(6, "Mortgage payment", "-9060"), on(7, "MONEY MART", "-2400"),
				on(8, "NSF fee", "-48"), on(9, "PLAYNOW.COM", "-600"),
				new Transaction(START.plusDays(10), "Fees", "", new BigDecimal("-12"), new BigDecimal("-5")))));

		assertEquals(List.of(new Reason("Spending is 101% of income", 30), new Reason("Gambling takes 5% of income", 5),
				new Reason("1 returned payment", 10), new Reason("1 payday loan transaction", 20),
				new Reason("Account overdrawn on 1 day with activity", 10)), assessment.reasons());
		assertEquals(25, assessment.score());
		assertEquals("Strained", assessment.band());
	}

	@Test
	void payingACardIsNotSpendingTwice() {
		Statement chequing = year("Scotiabank", CHEQUING, "0", "0", on(5, "Payroll dep.", "48000"),
				on(20, "CIBC VISA", "-12000"));
		Statement card = year("CIBC", CREDIT_CARD, "-500", "-1700", on(20, "PAYMENT THANK YOU", "12000"),
				bought("COSTCO WHOLESALE", "-13800"), bought("COSTCO WHOLESALE", "600"));

		assertMoney(1000, Assessor.assess(List.of(chequing)).spending());
		Assessment both = Assessor.assess(List.of(chequing, card));
		assertMoney(1100, both.spending());
		assertMoney(1700, both.cardDebt());
		assertEquals(List.of(new Reason("The amount owed on cards went up", 5)), both.reasons());
	}

	@Test
	void moneySentBetweenOwnAccountsIsNotSpending() {
		Assessment assessment = Assessor.assess(List.of(
				year("Tangerine", CHEQUING, "0", "0", on(5, "Payroll dep.", "48000"),
						on(10, "INTERAC e-Transfer To: Jordan Avery", "-6000"),
						on(30, "INTERAC e-Transfer To: Sam Okafor", "-1200")),
				year("Scotiabank", CHEQUING, "0", "0", on(11, "Deposit Free Interac E-Transfer", "6000"))));

		assertMoney(100, assessment.spending());
	}

	@Test
	void ofTwoIdenticalTransfersOnlyTheOneThatArrivedIsOwn() {
		Assessment assessment = Assessor.assess(List.of(
				year("Tangerine", CHEQUING, "0", "0", on(10, "INTERAC e-Transfer To: Jordan Avery", "-1200"),
						on(10, "INTERAC e-Transfer To: Jordan Avery", "-1200")),
				year("Scotiabank", CHEQUING, "0", "0", on(11, "Deposit Free Interac E-Transfer", "1200"))));

		assertMoney(100, assessment.spending());
	}

	@Test
	void aRegularDepositIsIncomeAndAOneOffIsNot() {
		Assessment assessment = Assessor.assess(List.of(year("Tangerine", CHEQUING, "0", "0",
				on(3, "EFT Deposit from NORTHWIND INC.", "1200"), on(17, "EFT Deposit from NORTHWIND INC.", "1150"),
				on(31, "EFT Deposit from NORTHWIND INC.", "1250"), on(40, "EFT Deposit from A BUYER", "9000"),
				on(50, "Deposit", "500"), on(64, "Deposit", "500"))));

		assertMoney(300, assessment.income());
		assertTrue(assessment.notes().stream().anyMatch(note -> note.startsWith("3 deposits, $833.")),
				assessment.notes().toString());
	}

	@Test
	void oneEftInAShortPeriodIsLikelyPay() {
		Assessment assessment = Assessor.assess(List.of(november(on(5, "EFT Deposit from NORTHWIND INC.", "3000"))));

		assertEquals(3000, assessment.income().doubleValue(), 50);
		assertEquals(100, assessment.score());
		assertTrue(assessment.notes().stream().anyMatch(note -> note.startsWith("1 electronic deposit (EFT)")),
				assessment.notes().toString());
	}

	@Test
	void otherSingleDepositsAreNotPay() {
		assertNull(Assessor.assess(List.of(november(on(5, "Deposit", "3000")))).score());
		assertNull(Assessor.assess(List.of(november(on(5, "EFT Deposit from", "3000")))).score());
		assertNull(Assessor.assess(List.of(november(on(5, "EFT Deposit from WEALTHSIMPLE INC.", "3000")))).score());
	}

	@Test
	void noIncomeMeansNoScore() {
		Assessment assessment = Assessor
				.assess(List.of(year("CIBC", CREDIT_CARD, "0", "-100", bought("FICTIONAL SHOP", "-100"))));

		assertNull(assessment.score());
		assertEquals("Not enough to score", assessment.band());
	}

	@Test
	void theSameStatementTwiceChangesNothing() {
		Statement statement = year("Scotiabank", CHEQUING, "0", "0", on(5, "Payroll dep.", "48000"),
				on(8, "NSF fee", "-48"));

		assertEquals(Assessor.assess(List.of(statement)), Assessor.assess(List.of(statement, statement)));
	}

	private static Statement year(String bank, Statement.Account account, String opening, String closing,
			Transaction... transactions) {
		return new Statement(bank, account, START, LocalDate.of(2025, 12, 31), new BigDecimal(opening),
				new BigDecimal(closing), null, null, List.of(transactions));
	}

	/** A month's statement; the days of its transactions do not matter here. */
	private static Statement november(Transaction... transactions) {
		return new Statement("Tangerine", CHEQUING, LocalDate.of(2025, 11, 1), LocalDate.of(2025, 11, 30),
				BigDecimal.ZERO, BigDecimal.ZERO, null, null, List.of(transactions));
	}

	private static Transaction on(int day, String kind, String amount) {
		return new Transaction(START.plusDays(day), kind, "", new BigDecimal(amount), null);
	}

	private static Transaction bought(String merchant, String amount) {
		return new Transaction(START.plusDays(15), "Retail and Grocery", merchant, new BigDecimal(amount), null);
	}

	/** Within a third of a percent, since 365 days are not quite twelve average months. */
	private static void assertMoney(double expected, BigDecimal actual) {
		assertEquals(expected, actual.doubleValue(), expected / 300);
	}

}
