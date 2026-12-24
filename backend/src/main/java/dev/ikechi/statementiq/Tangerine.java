package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Lines.AMOUNT;
import static dev.ikechi.statementiq.Lines.amount;
import static dev.ikechi.statementiq.Lines.text;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a Tangerine chequing statement. The layout is described in docs/tangerine.md. */
final class Tangerine {

	private static final String DAY = "([A-Z][a-z]+ \\d{1,2}, \\d{4})";
	private static final Pattern PERIOD = Pattern.compile(DAY + " [Tt]o " + DAY);
	private static final Pattern SUMMARY = Pattern.compile("^Tangerine Chequing Account \\d+ " + AMOUNT + "$");
	private static final Pattern ROW = Pattern
			.compile("^(\\d{1,2}) ([A-Z][a-z]{2,}) (\\d{4}) (?:(.+) )?" + AMOUNT + " " + AMOUNT + "$");
	private static final String HEADING = "Transaction Date Transaction Description Amount($) Balance($)";

	/** How far, in points, a wrapped part of a description may be from its dated line: up to three lines. */
	private static final double WRAP = 12;

	private Tangerine() {
	}

	private record Row(double baseline, LocalDate date, List<Part> parts, BigDecimal amount, BigDecimal balance) {

		String description() {
			return String.join(" ",
					parts.stream().sorted(Comparator.comparingDouble(Part::baseline)).map(Part::text).toList());
		}

	}

	private record Part(double baseline, String text) {
	}

	static Statement read(List<Word> words) {
		if (words.stream().noneMatch(word -> word.text().toLowerCase(Locale.ROOT).contains("tangerine"))) {
			throw new UnreadableStatementException("This does not look like a Tangerine statement.");
		}
		LocalDate from = null;
		LocalDate to = null;
		List<BigDecimal> accounts = new ArrayList<>();
		List<Row> rows = new ArrayList<>();
		int pages = words.stream().mapToInt(Word::page).max().orElse(0);
		for (int number = 1; number <= pages; number++) {
			int page = number;
			List<List<Word>> table = null;
			for (List<Word> line : Lines.of(words.stream().filter(word -> word.page() == page).toList())) {
				String text = text(line);
				Matcher period = PERIOD.matcher(text);
				Matcher account = SUMMARY.matcher(text);
				if (from == null && period.find()) {
					from = Lines.day(period.group(1));
					to = Lines.day(period.group(2));
				}
				else if (account.find()) {
					accounts.add(amount(account.group(1)));
				}
				else if (text.equals(HEADING)) {
					if (table != null || closed(rows)) {
						throw new UnreadableStatementException("There is more than one account's transactions.");
					}
					table = new ArrayList<>();
				}
				else if (table != null) {
					table.add(line);
				}
			}
			if (table != null) {
				rows.addAll(rows(table));
			}
		}
		if (from == null || accounts.size() != 1) {
			throw new UnreadableStatementException("The account summary is missing, or has several accounts.");
		}
		if (!closed(rows) || !rows.getFirst().description().equals("Opening Balance")
				|| rows.getLast().balance().compareTo(accounts.getFirst()) != 0) {
			throw new UnreadableStatementException("The transactions do not start and end where the summary says.");
		}
		return new Statement("Tangerine", Statement.Account.CHEQUING, from, to, rows.getFirst().balance(), rows.getLast().balance(), null, null,
				transactions(rows, from, to));
	}

	/** The rows on one page, down to the closing balance. */
	private static List<Row> rows(List<List<Word>> table) {
		List<Row> rows = new ArrayList<>();
		List<Part> loose = new ArrayList<>();
		for (List<Word> line : table) {
			String text = text(line);
			double baseline = line.getFirst().baseline();
			Matcher match = ROW.matcher(text);
			if (match.find()) {
				List<Part> parts = new ArrayList<>();
				if (match.group(4) != null) {
					parts.add(new Part(baseline, match.group(4)));
				}
				rows.add(new Row(baseline, Lines.day(match.group(2), match.group(1), Integer.parseInt(match.group(3))),
						parts, amount(match.group(5)), amount(match.group(6))));
				if (closed(rows)) {
					break;
				}
			}
			else if (text.matches("Page \\d+ of \\d+")) {
				break;
			}
			else {
				loose.add(new Part(baseline, text));
			}
		}
		for (Part part : loose) {
			Row nearest = rows.stream().min(Comparator.comparingDouble(row -> distance(row, part)))
					.filter(row -> distance(row, part) <= WRAP)
					.orElseThrow(() -> new UnreadableStatementException(
							"There is an unexpected line among the transactions."));
			nearest.parts().add(part);
		}
		return rows;
	}

	private static double distance(Row row, Part part) {
		return Math.abs(row.baseline() - part.baseline());
	}

	private static boolean closed(List<Row> rows) {
		return !rows.isEmpty() && rows.getLast().description().equals("Closing Balance");
	}

	/** The amounts have no sign, so the balance says which way the money went. */
	private static List<Transaction> transactions(List<Row> rows, LocalDate from, LocalDate to) {
		List<Transaction> transactions = new ArrayList<>();
		BigDecimal before = rows.getFirst().balance();
		for (Row row : rows.subList(1, rows.size() - 1)) {
			if (row.parts().isEmpty() || row.date().isBefore(from) || row.date().isAfter(to)) {
				throw new UnreadableStatementException(
						"A transaction has no description, or a date outside the statement's period.");
			}
			BigDecimal amount = row.balance().compareTo(before) < 0 ? row.amount().negate() : row.amount();
			transactions.add(new Transaction(row.date(), row.description(), "", amount, row.balance()));
			before = row.balance();
		}
		return transactions;
	}

}
