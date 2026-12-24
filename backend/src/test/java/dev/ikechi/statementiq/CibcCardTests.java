package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.MadeUp.left;
import static dev.ikechi.statementiq.MadeUp.right;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Made-up statements, laid out as docs/cibc-credit-card.md describes. */
class CibcCardTests {

	@TempDir
	Path dir;

	@Test
	void readsPaymentsChargesAndCategories() throws Exception {
		Statement statement = CibcCard.read(PdfWords.read(pdf("1,000.00", "$330.00", null)));

		assertEquals(Statement.Account.CREDIT_CARD, statement.account());
		assertEquals(LocalDate.of(2025, 12, 16), statement.from());
		assertEquals(LocalDate.of(2026, 1, 15), statement.to());
		assertEquals(new BigDecimal("-1200.00"), statement.opening());
		assertEquals(new BigDecimal("-330.00"), statement.closing());
		assertEquals(List.of(
				new Transaction(LocalDate.of(2025, 12, 20), "PAYMENT THANK YOU/PAIEMENT MERCI", "",
						new BigDecimal("1000.00"), null),
				new Transaction(LocalDate.of(2025, 12, 30), "Retail and Grocery", "MAPLE GROCER W1234 EDMONTON AB",
						new BigDecimal("-150.00"), null),
				new Transaction(LocalDate.of(2026, 1, 3), "Transportation", "NORTH GAS W77 EDMONTON AB",
						new BigDecimal("-30.00"), null),
				new Transaction(LocalDate.of(2026, 1, 4), "Retail and Grocery", "MAPLE GROCER W1234 EDMONTON AB",
						new BigDecimal("50.00"), null)),
				statement.transactions());
		assertTrue(statement.balances());
	}

	@Test
	void theCheckSaysOnlyWhetherItWorked() throws Exception {
		assertEquals("Balances match.", Check.result("cibc", pdf("1,000.00", "$330.00", null)));
		assertEquals("Balances don't match.", Check.result("cibc", pdf("1,000.01", "$330.00", null)));
		assertEquals("Balances don't match.", Check.result("cibc", pdf("1,000.00", "$330.01", null)));
		assertEquals("Could not read it.", Check.result("cibc", pdf("unclear", "$330.00", null)));
		assertEquals("Could not read it.", Check.result("cibc", pdf("1,000.00", "$330.00", "Something new")));
	}

	File pdf(String payment, String balance, String strayLine) throws Exception {
		File file = File.createTempFile("made-up", ".pdf", dir.toFile());
		try (PDDocument document = new PDDocument()) {
			PDPage first = new PDPage();
			PDPage second = new PDPage();
			document.addPage(first);
			document.addPage(second);
			try (PDPageContentStream page = new PDPageContentStream(document, first)) {
				left(page, 72.7, 107.5, "CIBC Example Card");
				summary(page, 179, "Previous balance", "$1,200.00");
				left(page, 90, 193.2, "Payments");
				right(page, 284.8, 193.2, "$1,000.00");
				summary(page, 223.7, "Total credits", "- $1,050.00");
				left(page, 418.3, 223.7, "TTY 1 800 555-0100");
				summary(page, 294.5, "Total charges", "+ $180.00");
				summary(page, 308.8, "Total balance =", balance);
				left(page, 415, 308.6, "Regular purchases 19.99%");
			}
			try (PDPageContentStream page = new PDPageContentStream(document, second)) {
				left(page, 36.7, 46, "Transactions from December 16 to January 15, 2026");
				left(page, 36.7, 64.3, "Your payments");
				heading(page, 77.3, 118.8, null);
				row(page, 94.5, "Dec 20", "Dec 21", 118.8, "PAYMENT THANK YOU/PAIEMENT MERCI", null, payment);
				left(page, 36.7, 107, "Total payments");
				right(page, 540.8, 107, "$1,000.00");
				left(page, 36.7, 135.8, "Your new charges and credits");
				left(page, 39.6, 154, "* Identifies transactions that earn more.");
				heading(page, 177.6, 122.4, "Spend Categories");
				left(page, 36.7, 198.2, "Card number 4000 XXXX XXXX 1234");
				row(page, 213.8, "Dec 30", "Jan 02", 122.8, "MAPLE GROCER W1234   EDMONTON     AB",
						"Retail and Grocery", "150.00");
				row(page, 227, "Jan 03", "Jan 05", 122.8, "NORTH GAS W77         EDMONTON     AB",
						"Transportation", "30.00");
				left(page, 109, 227.3, "Y");
				if (strayLine != null) {
					left(page, 36.7, 233.5, strayLine);
				}
				row(page, 240.2, "Jan 04", "Jan 06", 122.8, "MAPLE GROCER W1234   EDMONTON     AB",
						"Retail and Grocery", "-50.00");
				left(page, 36.7, 252.7, "Total for 4000 XXXX XXXX 1234");
				right(page, 540.8, 252.7, "$130.00");
				left(page, 481.7, 519.8, "Page 2 of 2");
				left(page, 14.4, 539.8, "Information about your CIBC Example Card account");
			}
			document.save(file);
		}
		return file;
	}

	private static void summary(PDPageContentStream page, double baseline, String label, String amount)
			throws Exception {
		left(page, 72.7, baseline, label);
		right(page, 382.2, baseline, amount);
	}

	private static void heading(PDPageContentStream page, double baseline, double description, String category)
			throws Exception {
		left(page, 36.7, baseline, "Trans");
		left(page, 78.7, baseline, "Post");
		left(page, 36.7, baseline + 7.9, "date");
		left(page, 78.7, baseline + 7.9, "date");
		left(page, description, baseline + 7.9, "Description");
		if (category != null) {
			left(page, 325.4, baseline + 7.9, category);
		}
		right(page, 540, baseline + 7.9, "Amount($)");
	}

	private static void row(PDPageContentStream page, double baseline, String date, String posted, double column,
			String description, String category, String amount) throws Exception {
		left(page, 36.7, baseline, date);
		left(page, 78.7, baseline, posted);
		left(page, column, baseline, description);
		if (category != null) {
			left(page, 341.5, baseline, category);
		}
		right(page, 539.8, baseline, amount);
	}

}
