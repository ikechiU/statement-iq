package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What every bank's reader needs: words put into lines, and text turned into amounts and dates. */
final class Lines {

	static final String AMOUNT = "(-?\\$?\\d{1,3}(?:,\\d{3})*\\.\\d{2})";

	private Lines() {
	}

	/** The lines of one page, top to bottom, each from left to right. */
	static List<List<Word>> of(List<Word> page) {
		List<List<Word>> lines = new ArrayList<>();
		for (Word word : page.stream().sorted(Comparator.comparingDouble(Word::baseline)).toList()) {
			if (lines.isEmpty() || word.baseline() - lines.getLast().getFirst().baseline() >= 1) {
				lines.add(new ArrayList<>());
			}
			lines.getLast().add(word);
		}
		lines.forEach(line -> line.sort(Comparator.comparingDouble(Word::left)));
		return lines;
	}

	static String text(List<Word> line) {
		return String.join(" ", line.stream().map(Word::text).toList());
	}

	static BigDecimal amount(String text) {
		return new BigDecimal(text.replaceAll("[$,]", ""));
	}

	/** "June 9, 2026" */
	static LocalDate day(String text) {
		String[] parts = text.split("[ ,]+");
		return day(parts[0], parts[1], Integer.parseInt(parts[2]));
	}

	/** The month may be shortened to three letters or more. */
	static LocalDate day(String month, String day, int year) {
		for (Month candidate : Month.values()) {
			if (month.length() >= 3 && candidate.name().startsWith(month.toUpperCase(Locale.ROOT))) {
				try {
					return LocalDate.of(year, candidate, Integer.parseInt(day));
				}
				catch (DateTimeException | NumberFormatException ex) {
					break;
				}
			}
		}
		throw new UnreadableStatementException("A date could not be read.");
	}

}
