package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Lines.AMOUNT;
import static dev.ikechi.statementiq.Lines.amount;
import static dev.ikechi.statementiq.Lines.text;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a Scotiabank chequing statement. The layout is described in docs/scotiabank.md. */
final class Scotiabank {

	private static final String DAY = "([A-Z][a-z]+ \\d{1,2}, \\d{4})";
	private static final Pattern OPENING = Pattern.compile("^Opening Balance on " + DAY + " " + AMOUNT + "$");
	private static final Pattern CLOSING = Pattern.compile("^Closing Balance on " + DAY + " " + AMOUNT + "$");
	private static final Pattern TOTAL_OUT = Pattern.compile("total withdrawals " + AMOUNT + "$");
	private static final Pattern TOTAL_IN = Pattern.compile("total deposits " + AMOUNT + "$");

	/** How far, in points, a word may be from its column. */
	private static final double SLACK = 3;

	private Scotiabank() {
	}

	/** Column edges, taken from a page's own table heading. */
	private record Columns(double baseline, double details, double out, double in, double balance) {
	}

	private record Row(LocalDate date, String kind, List<String> details, BigDecimal out, BigDecimal in,
			BigDecimal balance) {
	}

	static Statement read(List<Word> words) {
		if (words.stream().noneMatch(word -> word.text().toLowerCase(Locale.ROOT).contains("scotiabank"))) {
			throw new UnreadableStatementException("This does not look like a Scotiabank statement.");
		}
		int pages = words.stream().mapToInt(Word::page).max().orElse(0);
		LocalDate from = null;
		LocalDate to = null;
		BigDecimal opening = null;
		BigDecimal closing = null;
		BigDecimal totalOut = null;
		BigDecimal totalIn = null;
		List<Row> rows = new ArrayList<>();
		for (int number = 1; number <= pages && !closed(rows); number++) {
			int page = number;
			List<Word> onPage = words.stream().filter(word -> word.page() == page).toList();
			Columns columns = columns(onPage);
			if (columns == null) {
				continue;
			}
			List<List<Word>> lines = Lines.of(
					onPage.stream().filter(word -> word.right() <= columns.balance() + SLACK).toList());
			if (from == null) {
				for (List<Word> line : lines) {
					String text = text(line);
					Matcher match = OPENING.matcher(text);
					if (match.find()) {
						from = Lines.day(match.group(1));
						opening = amount(match.group(2));
					}
					match = CLOSING.matcher(text);
					if (match.find()) {
						to = Lines.day(match.group(1));
						closing = amount(match.group(2));
					}
					match = TOTAL_OUT.matcher(text);
					if (match.find()) {
						totalOut = amount(match.group(1));
					}
					match = TOTAL_IN.matcher(text);
					if (match.find()) {
						totalIn = amount(match.group(1));
					}
				}
				if (from == null || to == null || totalOut == null || totalIn == null) {
					throw new UnreadableStatementException("The account summary is missing or incomplete.");
				}
			}
			readRows(lines, columns, from, to, rows);
		}
		if (!closed(rows) || !rows.getFirst().kind().equals("Opening Balance")
				|| rows.getFirst().balance().compareTo(opening) != 0
				|| rows.getLast().balance().compareTo(closing) != 0) {
			throw new UnreadableStatementException("The transactions do not start and end where the summary says.");
		}
		return new Statement("Scotiabank", Statement.Account.CHEQUING, from, to, opening, closing, totalOut, totalIn,
				rows.subList(1, rows.size() - 1).stream().map(Scotiabank::transaction).toList());
	}

	private static Columns columns(List<Word> page) {
		for (Word heading : page) {
			if (!heading.text().equals("Transactions")) {
				continue;
			}
			List<Word> line = page.stream().filter(word -> Math.abs(word.baseline() - heading.baseline()) < 1)
					.sorted(Comparator.comparingDouble(Word::left)).toList();
			List<Word> units = line.stream().filter(word -> word.text().equals("($)")).toList();
			if (units.size() == 3 && text(line).contains("Date Transactions withdrawn ($) deposited ($) Balance ($)")) {
				return new Columns(heading.baseline(), heading.left(), units.get(0).right(), units.get(1).right(),
						units.get(2).right());
			}
		}
		return null;
	}

	private static void readRows(List<List<Word>> lines, Columns columns, LocalDate from, LocalDate to,
			List<Row> rows) {
		for (List<Word> line : lines) {
			if (line.getFirst().baseline() <= columns.baseline() + 1) {
				continue;
			}
			List<Word> date = line.stream().filter(word -> word.right() < columns.details()).toList();
			if (date.isEmpty()) {
				if (text(line).startsWith("continued on")) {
					return;
				}
				if (Math.abs(line.getFirst().left() - columns.details()) > SLACK) {
					throw new UnreadableStatementException("There is an unexpected line among the transactions.");
				}
				if (rows.isEmpty() || amountIn(line, columns.balance()) != null) {
					throw new UnreadableStatementException("A transaction has no date.");
				}
				rows.getLast().details().add(text(line));
				continue;
			}
			BigDecimal out = amountIn(line, columns.out());
			BigDecimal in = amountIn(line, columns.in());
			BigDecimal balance = amountIn(line, columns.balance());
			String kind = text(line.stream().filter(word -> word.left() >= columns.details() - SLACK)
					.filter(word -> !isAmountIn(word, columns.out()) && !isAmountIn(word, columns.in())
							&& !isAmountIn(word, columns.balance()))
					.toList());
			boolean total = kind.equals("Opening Balance") || kind.equals("Closing Balance");
			if (balance == null || (total ? out != null || in != null : (out == null) == (in == null))) {
				throw new UnreadableStatementException("A transaction does not have one amount and a balance.");
			}
			rows.add(new Row(day(text(date), from, to), kind, new ArrayList<>(), out, in, balance));
			if (closed(rows)) {
				return;
			}
		}
	}

	private static boolean closed(List<Row> rows) {
		return !rows.isEmpty() && rows.getLast().kind().equals("Closing Balance");
	}

	private static Transaction transaction(Row row) {
		return new Transaction(row.date(), row.kind(), String.join(" ", row.details()),
				row.out() == null ? row.in() : row.out().negate(), row.balance());
	}

	private static boolean isAmountIn(Word word, double column) {
		return Math.abs(word.right() - column) <= SLACK && word.text().matches(AMOUNT);
	}

	private static BigDecimal amountIn(List<Word> line, double column) {
		return line.stream().filter(word -> isAmountIn(word, column)).findFirst().map(word -> amount(word.text()))
				.orElse(null);
	}

	/** "Jun 9", in the year that puts it inside the statement's period, which may run from December to January. */
	private static LocalDate day(String text, LocalDate from, LocalDate to) {
		String[] parts = text.split(" ");
		if (parts.length == 2) {
			for (int year = from.getYear(); year <= to.getYear(); year++) {
				if (parts[1].equals("29") && !Year.isLeap(year) && parts[0].startsWith("Feb")) {
					continue;
				}
				LocalDate day = Lines.day(parts[0], parts[1], year);
				if (!day.isBefore(from) && !day.isAfter(to)) {
					return day;
				}
			}
		}
		throw new UnreadableStatementException("A transaction's date is outside the statement's period.");
	}

}
