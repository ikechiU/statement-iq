package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Three months of a made-up person's money, for visitors who have no statement to hand. */
final class Sample {

	private Sample() {
	}

	static List<Statement> statements() {
		List<Statement> statements = new ArrayList<>();
		BigDecimal bank = new BigDecimal("2140.00");
		BigDecimal card = new BigDecimal("-815.40");
		for (int i = 0; i < 3; i++) {
			YearMonth month = YearMonth.of(2026, 9).plusMonths(i);
			BigDecimal paid = card.negate();
			List<Transaction> chequing = new ArrayList<>(List.of(
					line(month, 1, "Withdrawal", "Harbourview Property Management Rent", "-1650.00"),
					line(month, 4, "Deposit", "Payroll dep. Northwind Outfitters", "1985.20"),
					line(month, 6, "Bill payment", "EPCOR Utilities", i == 2 ? "-168.35" : "-131.10"),
					line(month, 8, "Point of sale purchase", "Save-On-Foods #0000 Edmonton ABCA", "-96.42"),
					line(month, 11, "Bill payment", "TELUS Mobility", "-68.25"),
					line(month, 14, "Withdrawal", "Free Interac E-Transfer", "-120.00"),
					line(month, 18, "Deposit", "Payroll dep. Northwind Outfitters", "1985.20"),
					line(month, 20, "Bill payment", "CIBC Credit Card", paid.negate().toString()),
					line(month, 22, "Withdrawal", "Prairie Auto Loan", "-289.00"),
					line(month, 25, "ABM withdrawal", "The Corner #0 Edmonton AB", "-60.00"),
					line(month, 28, "Service charge", "Monthly fee", "-11.95")));
			if (i == 1) {
				chequing.add(line(month, 16, "Service charge", "NSF returned payment fee", "-45.00"));
			}
			BigDecimal opening = bank;
			List<Transaction> running = new ArrayList<>();
			chequing.sort(Comparator.comparing(Transaction::date));
			for (Transaction line : chequing) {
				bank = bank.add(line.amount());
				running.add(new Transaction(line.date(), line.kind(), line.details(), line.amount(), bank));
			}
			statements.add(new Statement("Scotiabank", Statement.Account.CHEQUING, month.atDay(1), month.atEndOfMonth(),
					opening, bank, null, null, running));

			List<Transaction> bought = List.of(
					line(month, 3, "Retail and Grocery", "COSTCO WHOLESALE W000 EDMONTON AB", "-212.38"),
					line(month, 7, "Transportation", "PETRO-CANADA 00000 EDMONTON AB", "-64.10"),
					line(month, 9, "Hotel, Entertainment and Recreation", "NETFLIX.COM", "-20.99"),
					line(month, 13, "Restaurants", "TIM HORTONS #0000 EDMONTON AB", "-11.45"),
					line(month, 17, "Restaurants", "LITTLE LANTERN NOODLES EDMONTON AB", "-48.60"),
					line(month, 20, "PAYMENT THANK YOU", "", paid.toString()),
					line(month, 21, "Retail and Grocery", "AMAZON.CA", i == 2 ? "-518.77" : "-74.99"),
					line(month, 24, "Health and Education", "SHOPPERS DRUG MART 000 EDMONTON AB", "-37.26"),
					line(month, 27, "Professional and Financial Services", "BRIGHTSIDE STUDIO", "-85.00"));
			BigDecimal owed = card;
			for (Transaction line : bought) {
				card = card.add(line.amount());
			}
			statements.add(new Statement("CIBC", Statement.Account.CREDIT_CARD, month.atDay(1), month.atEndOfMonth(),
					owed, card, null, null, bought));
		}
		return statements;
	}

	private static Transaction line(YearMonth month, int day, String kind, String details, String amount) {
		LocalDate date = month.atDay(day);
		return new Transaction(date, kind, details, new BigDecimal(amount), null);
	}

}
