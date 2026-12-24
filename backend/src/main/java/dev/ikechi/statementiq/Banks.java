package dev.ikechi.statementiq;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;

/** The banks that can be read, and how the local tools ask for a statement. */
final class Banks {

	private static final Map<String, Function<List<Word>, Statement>> READERS = Map.of("scotiabank", Scotiabank::read,
			"tangerine", Tangerine::read, "cibc", CibcCard::read);

	private Banks() {
	}

	static Statement read(String bank, File pdf) throws IOException {
		return READERS.get(bank).apply(PdfWords.read(pdf));
	}

	/** Reads a statement from any known bank. Each reader refuses a layout that is not its own. */
	static Statement read(File pdf) throws IOException {
		return read(Files.readAllBytes(pdf.toPath()));
	}

	static Statement read(byte[] pdf) throws IOException {
		List<Word> words = PdfWords.read(pdf);
		for (Function<List<Word>, Statement> reader : READERS.values()) {
			try {
				return reader.apply(words);
			}
			catch (UnreadableStatementException ex) {
				// Try the next bank
			}
		}
		throw new UnreadableStatementException("This is not a layout we can read yet.");
	}

	/** The PDF for a tool started with these arguments, or null if none was chosen. */
	static File statement(String tool, String[] args) {
		if (args.length == 0 || !READERS.containsKey(args[0])) {
			System.err.println("Usage: ./" + tool + " <bank>, where the bank is "
					+ String.join(" or ", new TreeSet<>(READERS.keySet())));
			System.exit(2);
		}
		return args.length > 1 ? new File(args[1]) : choose(args[0]);
	}

	/** A file window, so the statement's path never appears in a terminal. */
	private static File choose(String bank) {
		FileDialog dialog = new FileDialog((Frame) null, "Choose your " + bank + " statement", FileDialog.LOAD);
		dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".pdf"));
		dialog.setVisible(true);
		return dialog.getFile() == null ? null : new File(dialog.getDirectory(), dialog.getFile());
	}

}
