import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Writes down where the text sits on a bank statement without saying what it is. Every digit becomes 9
 * and every letter x, except in the words of {@link #KEPT}. Runs on this computer only: it makes no
 * network calls, and never prints the statement's name, location or contents.
 */
public class Mask {

	/** Words any statement could have. No names, merchants or places; add nothing that could be personal. */
	static final Set<String> KEPT = Set.of(
			// Headings and totals
			"account", "accounts", "activity", "amount", "amounts", "balance", "balances", "closing", "credit",
			"credits", "date", "debit", "debits", "deducted", "added", "deposit", "deposits", "deposited",
			"description", "details", "ending", "forward", "from", "number", "of", "on", "opening", "page",
			"period", "statement", "summary", "the", "to", "total", "totals", "transaction", "transactions",
			"withdrawal", "withdrawals", "withdrawn", "your", "and", "in", "out", "money", "continued", "posted",
			"effective", "for",
			// Kinds of transaction
			"abm", "atm", "bill", "cheque", "chequing", "e-transfer", "fee", "fees", "interac", "interest",
			"monthly", "nsf", "overdraft", "payment", "payroll", "point", "pre-authorized", "purchase", "sale",
			"savings", "service", "transfer",
			// Months
			"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec", "january",
			"february", "march", "april", "june", "july", "august", "september", "october", "november",
			"december",
			// Banks
			"scotiabank", "tangerine", "cibc", "rbc", "td", "bmo");

	public static void main(String[] args) throws IOException {
		if (args.length == 0 || !args[0].matches("[a-z]+")) {
			System.err.println("Usage: ./mask <bank>, for example: ./mask scotiabank");
			System.exit(2);
		}
		File statement = args.length > 1 ? new File(args[1]) : choose(args[0]);
		if (statement == null) {
			System.out.println("Nothing chosen.");
			System.exit(1);
		}
		String layout;
		try {
			layout = layout(statement);
		}
		catch (IOException ex) {
			// The library's message could quote the file.
			System.err.println("That file could not be read. Is it the original PDF, without a password?");
			System.exit(1);
			return;
		}
		if (layout.lines().noneMatch(line -> line.startsWith("  "))) {
			System.err.println("No text in that PDF. It may be a scan; download the original from online banking.");
			System.exit(1);
		}
		Path out = Path.of(System.getProperty("mask.out", "masked"), args[0] + ".txt");
		Files.createDirectories(out.getParent());
		Files.writeString(out, layout);
		System.out.println("Masked layout written to " + out + ". Read it before you share it.");
		System.out.println(report(layout));
		System.exit(0);
	}

	/** A file window, so the statement's path never appears in a terminal. */
	private static File choose(String bank) {
		FileDialog dialog = new FileDialog((Frame) null, "Choose your " + bank + " statement", FileDialog.LOAD);
		dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".pdf"));
		dialog.setVisible(true);
		return dialog.getFile() == null ? null : new File(dialog.getDirectory(), dialog.getFile());
	}

	/** One line per word: left edge, right edge, baseline, font size, masked text. */
	static String layout(File statement) throws IOException {
		StringBuilder out = new StringBuilder("left right baseline size text\n");
		try (PDDocument document = Loader.loadPDF(statement)) {
			PDFTextStripper stripper = new PDFTextStripper() {
				@Override
				protected void startPage(org.apache.pdfbox.pdmodel.PDPage page) {
					out.append(String.format(Locale.ROOT, "page %d, %.0f x %.0f%n", getCurrentPageNo(),
							page.getMediaBox().getWidth(), page.getMediaBox().getHeight()));
				}

				@Override
				protected void writeString(String text, List<TextPosition> positions) {
					TextPosition first = positions.getFirst();
					TextPosition last = positions.getLast();
					out.append(String.format(Locale.ROOT, "  %.1f %.1f %.1f %.1f %s%n", first.getXDirAdj(),
							last.getXDirAdj() + last.getWidthDirAdj(), first.getYDirAdj(), first.getFontSizeInPt(),
							mask(text)));
				}
			};
			stripper.setSortByPosition(true);
			stripper.getText(document);
		}
		return out.toString();
	}

	/** How much was hidden, and every different word that was not, so there is a short list to check. */
	static String report(String layout) {
		List<String> words = layout.lines().filter(line -> line.startsWith("  "))
				.flatMap(line -> Stream.of(line.replaceFirst("^(\\s+\\S+){4}", "").split("\\s+")))
				.filter(word -> !word.isEmpty()).toList();
		List<String> readable = words.stream().filter(word -> KEPT.contains(bare(word))).toList();
		return "%d words: %d hidden, %d left readable. The readable ones are: %s.".formatted(words.size(),
				words.size() - readable.size(), readable.size(),
				String.join(", ", new TreeSet<>(readable.stream().map(Mask::bare).toList())));
	}

	static String mask(String text) {
		StringBuilder masked = new StringBuilder();
		for (String word : text.split("(?<=\\s)|(?=\\s)")) {
			masked.append(KEPT.contains(bare(word)) ? word : hide(word));
		}
		return masked.toString();
	}

	private static String bare(String word) {
		return word.toLowerCase(Locale.ROOT).replaceAll("^\\W+|\\W+$", "");
	}

	private static String hide(String word) {
		StringBuilder hidden = new StringBuilder();
		word.codePoints().forEach(c -> {
			if (Character.isDigit(c)) {
				hidden.append('9');
			}
			else if (Character.isLetter(c)) {
				hidden.append(Character.isUpperCase(c) ? 'X' : 'x');
			}
			else if (c < 128) {
				hidden.append((char) c);
			}
			else {
				hidden.append('?');
			}
		});
		return hidden.toString();
	}

}
