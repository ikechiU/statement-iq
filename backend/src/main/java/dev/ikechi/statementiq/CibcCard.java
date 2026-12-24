package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Lines.AMOUNT;
import static dev.ikechi.statementiq.Lines.amount;
import static dev.ikechi.statementiq.Lines.text;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a CIBC credit card statement. The layout is described in docs/cibc-credit-card.md. */
final class CibcCard {

	private static final Pattern PERIOD = Pattern
			.compile("^Transactions from ([A-Z][a-z]+) (\\d{1,2})(?:, (\\d{4}))? to ([A-Z][a-z]+ \\d{1,2}, \\d{4})$");
	private static final Pattern PREVIOUS = Pattern.compile("^(?!Total)\\S+ balance " + AMOUNT + "$");
	private static final Pattern CREDITS = Pattern.compile("^Total credits - ?" + AMOUNT + "$");
	private static final Pattern CHARGES = Pattern.compile("^Total \\S+ \\+ ?" + AMOUNT + "$");
	private static final Pattern BALANCE = Pattern.compile("^Total balance = ?" + AMOUNT + "$");
	private static final Pattern HEADING = Pattern.compile("^date date Description (?:.+ )?Amount\\(\\$\\)$");
	private static final Pattern DATES = Pattern
			.compile("^([A-Z][a-z]{2}) (\\d{1,2}) [A-Z][a-z]{2} \\d{1,2}(?: \\S+)?$");

	/** The summary is left of this; another column is to its right. */
	private static final double SUMMARY_EDGE = 400;

	/** How far, in points, a word may be from its column. */
	private static final double SLACK = 3;

	private CibcCard() {
	}

	/** Column edges from a table's own heading. The category is null in a table without one. */
	private record Columns(double description, Double category, double amount) {
	}

	static Statement read(List<Word> words) {
		if (words.stream().noneMatch(word -> word.text().toLowerCase(Locale.ROOT).contains("cibc"))) {
			throw new UnreadableStatementException("This does not look like a CIBC statement.");
		}
		List<List<Word>> summary = Lines
				.of(words.stream().filter(word -> word.page() == 1 && word.left() < SUMMARY_EDGE).toList());
		BigDecimal previous = find(summary, PREVIOUS);
		BigDecimal credits = find(summary, CREDITS);
		BigDecimal charges = find(summary, CHARGES);
		BigDecimal balance = find(summary, BALANCE);

		LocalDate from = null;
		LocalDate to = null;
		List<Transaction> transactions = new ArrayList<>();
		boolean payments = false;
		int pages = words.stream().mapToInt(Word::page).max().orElse(0);
		for (int number = 1; number <= pages; number++) {
			int page = number;
			Columns columns = null;
			boolean ended = false;
			for (List<Word> line : Lines.of(words.stream().filter(word -> word.page() == page).toList())) {
				String text = text(line);
				Matcher period = PERIOD.matcher(text);
				if (from == null && period.find()) {
					to = Lines.day(period.group(4));
					from = period.group(3) == null ? day(period.group(1), period.group(2), to)
							: Lines.day(period.group(1), period.group(2), Integer.parseInt(period.group(3)));
				}
				else if (text.startsWith("Your ")) {
					payments = text.equals("Your payments");
					columns = null;
				}
				else if (HEADING.matcher(text).find()) {
					columns = columns(line);
					ended = false;
				}
				else if (columns != null) {
					Columns table = columns;
					Matcher dates = DATES
							.matcher(text(line.stream().filter(word -> word.left() < table.description() - SLACK).toList()));
					if (dates.find()) {
						if (to == null) {
							throw new UnreadableStatementException("The statement's period is missing.");
						}
						transactions.add(transaction(line, table, day(dates.group(1), dates.group(2), to), payments));
					}
					else if (text.startsWith("Total ") || text.matches("Page \\d+ of \\d+")) {
						ended = true;
					}
					else if (!ended && !text.matches("\\S+ number .+")) {
						throw new UnreadableStatementException("There is an unexpected line among the transactions.");
					}
				}
			}
		}
		if (from == null) {
			throw new UnreadableStatementException("The statement's period is missing.");
		}
		return new Statement("CIBC", Statement.Account.CREDIT_CARD, from, to, previous.negate(), balance.negate(), charges,
				credits, transactions);
	}

	private static BigDecimal find(List<List<Word>> lines, Pattern pattern) {
		return lines.stream().map(line -> pattern.matcher(text(line))).filter(Matcher::find).findFirst()
				.map(match -> amount(match.group(1)))
				.orElseThrow(() -> new UnreadableStatementException("The account summary is missing or incomplete."));
	}

	private static Columns columns(List<Word> heading) {
		// date, date, Description, then a category of any number of words, then the amount
		return new Columns(heading.get(2).left(), heading.size() > 4 ? heading.get(3).left() : null,
				heading.getLast().right());
	}

	private static Transaction transaction(List<Word> line, Columns columns, LocalDate date, boolean payment) {
		Word last = line.getLast();
		if (!last.text().matches(AMOUNT) || Math.abs(last.right() - columns.amount()) > SLACK) {
			throw new UnreadableStatementException("A transaction has no amount.");
		}
		List<Word> middle = line.subList(0, line.size() - 1).stream()
				.filter(word -> word.left() >= columns.description() - SLACK).toList();
		String description = text(middle.stream().filter(word -> !isCategory(word, columns)).toList());
		String category = text(middle.stream().filter(word -> isCategory(word, columns)).toList());
		BigDecimal amount = payment ? amount(last.text()) : amount(last.text()).negate();
		return category.isEmpty() ? new Transaction(date, description, "", amount, null)
				: new Transaction(date, category, description, amount, null);
	}

	private static boolean isCategory(Word word, Columns columns) {
		return columns.category() != null && word.left() >= columns.category() - SLACK;
	}

	/** A date without a year is in the year before the statement's end, which may be in January. */
	private static LocalDate day(String month, String day, LocalDate to) {
		LocalDate date = Lines.day(month, day, to.getYear());
		return date.isAfter(to) ? date.minusYears(1) : date;
	}

}
