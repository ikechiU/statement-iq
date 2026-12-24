package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.MadeUp.left;
import static dev.ikechi.statementiq.MadeUp.right;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Made-up statements, laid out as docs/scotiabank.md describes. */
class ScotiabankTests {

	@TempDir
	Path dir;

	@Test
	void readsEveryTransactionOnBothPages() throws Exception {
		Statement statement = Scotiabank.read(PdfWords.read(pdf("1,204.50", "120.00", "scotiabank")));

		assertEquals(LocalDate.of(2025, 12, 9), statement.from());
		assertEquals(LocalDate.of(2026, 1, 8), statement.to());
		assertEquals(4, statement.transactions().size());
		assertEquals(new Transaction(LocalDate.of(2025, 12, 12), "Deposit", "10020030 Free Interac E-Transfer",
				new BigDecimal("1204.50"), new BigDecimal("1209.50")), statement.transactions().get(0));
		assertEquals(new Transaction(LocalDate.of(2025, 12, 30), "Point of sale purchase",
				"Maple Grocer #1234 Edmonton ABCA", new BigDecimal("-84.25"), new BigDecimal("1125.25")),
				statement.transactions().get(1));
		assertEquals("", statement.transactions().get(2).details());
		assertEquals(LocalDate.of(2026, 1, 3), statement.transactions().get(3).date());
		assertTrue(statement.balances());
	}

	@Test
	void noticesAnAmountOrTotalThatDoesNotAddUp() throws Exception {
		assertFalse(Scotiabank.read(PdfWords.read(pdf("1,204.51", "120.00", "scotiabank"))).balances());
		assertFalse(Scotiabank.read(PdfWords.read(pdf("1,204.50", "120.01", "scotiabank"))).balances());
	}

	@Test
	void refusesWhatItDoesNotUnderstand() throws Exception {
		File otherBank = pdf("1,204.50", "120.00", "example");
		assertThrows(UnreadableStatementException.class, () -> Scotiabank.read(PdfWords.read(otherBank)));
		File noAmount = pdf("unclear", "120.00", "scotiabank");
		assertThrows(UnreadableStatementException.class, () -> Scotiabank.read(PdfWords.read(noAmount)));
	}

	@Test
	void theCheckSaysOnlyWhetherItWorked() throws Exception {
		assertEquals("Balances match.", Check.result("scotiabank", pdf("1,204.50", "120.00", "scotiabank")));
		assertEquals("Balances don't match.", Check.result("scotiabank", pdf("1,204.51", "120.00", "scotiabank")));
		assertEquals("Could not read it.", Check.result("scotiabank", pdf("unclear", "120.00", "scotiabank")));
	}

	File pdf(String deposit, String totalOut, String site) throws Exception {
		File file = File.createTempFile("made-up", ".pdf", dir.toFile());
		try (PDDocument document = new PDDocument()) {
			PDPage first = new PDPage();
			PDPage second = new PDPage();
			document.addPage(first);
			document.addPage(second);
			try (PDPageContentStream page = new PDPageContentStream(document, first)) {
				left(page, 73, 147.8, "MX JORDAN AVERY");
				left(page, 454.8, 234.5, "www." + site + ".com");
				summary(page, 276, "Opening Balance on December 9, 2025", "$5.00");
				summary(page, 289.9, "Minus total withdrawals", "$" + totalOut);
				summary(page, 303.8, "Plus total deposits", "$1,204.50");
				summary(page, 324, "Closing Balance on January 8, 2026", "$1,089.50");
				heading(page, 397.9);
				row(page, 415.9, "Dec 9", "Opening Balance", null, null, "5.00");
				row(page, 433.4, "Dec 12", "Deposit", null, deposit, "1,209.50");
				left(page, 112.8, 442.3, "10020030 Free Interac E-Transfer");
				left(page, 454.8, 433.4, "Notice 12.00 in the side column");
				left(page, 454.8, 438, "between two lines");
				row(page, 460, "Dec 30", "Point of sale purchase", "84.25", null, "1,125.25");
				left(page, 112.8, 469, "Maple Grocer #1234 Edmonton ABCA");
				left(page, 336, 750, "continued on next page");
				left(page, 552, 774, "Page 1 of 2");
			}
			try (PDPageContentStream page = new PDPageContentStream(document, second)) {
				heading(page, 193.9);
				row(page, 211.4, "Jan 2", "ABM withdrawal", "20.00", null, "1,105.25");
				row(page, 229, "Jan 3", "Point of sale purchase", "15.75", null, "1,089.50");
				left(page, 112.8, 238, "Corner Cafe Edmonton ABCA");
				row(page, 255.5, "Jan 8", "Closing Balance", null, null, "$1,089.50");
				left(page, 552, 774, "Page 2 of 2");
			}
			document.save(file);
		}
		return file;
	}

	private static void summary(PDPageContentStream page, double baseline, String label, String amount)
			throws Exception {
		left(page, 73, baseline, label);
		right(page, 436, baseline, amount);
	}

	private static void heading(PDPageContentStream page, double baseline) throws Exception {
		left(page, 73, baseline, "Date");
		left(page, 112.8, baseline, "Transactions");
		right(page, 306, baseline, "withdrawn ($)");
		right(page, 371, baseline, "deposited ($)");
		right(page, 436, baseline, "Balance ($)");
	}

	private static void row(PDPageContentStream page, double baseline, String date, String kind, String out,
			String in, String balance) throws Exception {
		left(page, 73, baseline, date);
		left(page, 112.8, baseline, kind);
		if (out != null) {
			right(page, 306, baseline, out);
		}
		if (in != null) {
			right(page, 371, baseline, in);
		}
		right(page, 436, baseline, balance);
	}

}
