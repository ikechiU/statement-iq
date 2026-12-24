package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.MadeUp.left;
import static dev.ikechi.statementiq.MadeUp.right;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

/** Made-up statements, laid out as docs/tangerine.md describes. */
class TangerineTests {

	@TempDir
	Path dir;

	@Test
	void readsWrappedDescriptionsAndWorksOutTheDirection() throws Exception {
		Statement statement = Tangerine.read(PdfWords.read(pdf("60.00", "12.50", false)));

		assertEquals(LocalDate.of(2025, 11, 1), statement.from());
		assertEquals(LocalDate.of(2025, 11, 30), statement.to());
		assertEquals(List.of(
				transaction(3, "Internet Deposit from Tangerine Savings Account - 4000111222", "60.00", "72.50"),
				transaction(4, "INTERAC e-Transfer To: Sam Okafor", "-70.00", "2.50"),
				transaction(14, "EFT Deposit from NORTHWIND INC.", "910.00", "912.50"),
				transaction(15, "Scheduled Internet Withdrawal to Tangerine Savings Account - 4000111222", "-900.00",
						"12.50")),
				statement.transactions());
		assertTrue(statement.balances());
	}

	@Test
	void theCheckSaysOnlyWhetherItWorked() throws Exception {
		assertEquals("Balances match.", Check.result("tangerine", pdf("60.00", "12.50", false)));
		assertEquals("Balances don't match.", Check.result("tangerine", pdf("60.01", "12.50", false)));
		assertEquals("Could not read it.", Check.result("tangerine", pdf("60.00", "12.51", false)));
		assertEquals("Could not read it.", Check.result("scotiabank", pdf("60.00", "12.50", false)));
	}

	@Test
	void refusesALineItCannotPlace() throws Exception {
		File pdf = pdf("60.00", "12.50", true);
		assertThrows(UnreadableStatementException.class, () -> Tangerine.read(PdfWords.read(pdf)));
	}

	private static Transaction transaction(int day, String description, String amount, String balance) {
		return new Transaction(LocalDate.of(2025, 11, day), description, "", new BigDecimal(amount),
				new BigDecimal(balance));
	}

	File pdf(String deposit, String summary, boolean strayLine) throws Exception {
		File file = File.createTempFile("made-up", ".pdf", dir.toFile());
		try (PDDocument document = new PDDocument()) {
			PDPage first = new PDPage();
			document.addPage(first);
			try (PDPageContentStream page = new PDPageContentStream(document, first)) {
				left(page, 440.2, 136.3, "www.tangerine.ca");
				left(page, 377.2, 177.9, "November 01, 2025 To November 30, 2025");
				left(page, 43.2, 213.5, "JORDAN AVERY");
				left(page, 43.2, 384, "Tangerine Chequing Account");
				left(page, 300, 384, "4000333444");
				right(page, 571, 384, summary);
				left(page, 43.2, 417.5, "The Details - Tangerine Chequing Account - 4000333444");
				left(page, 43.2, 478.6, "Transaction Date");
				left(page, 202.7, 478.6, "Transaction Description");
				right(page, 490, 478.6, "Amount($)");
				right(page, 570.7, 478.6, "Balance($)");
				row(page, 491.7, "01 Nov 2025", "Opening Balance", "0.00", "12.50");
				left(page, 202.7, 505.8, "Internet Deposit from Tangerine Savings Account -");
				row(page, 511.2, "03 Nov 2025", null, deposit, "72.50");
				left(page, 202.7, 516.6, "4000111222");
				row(page, 530.7, "04 Nov 2025", "INTERAC e-Transfer To: Sam Okafor", "70.00", "2.50");
				row(page, 544.8, "14 Nov 2025", "EFT Deposit from NORTHWIND INC.", "910.00", "912.50");
				left(page, 202.7, 558.9, "Scheduled Internet Withdrawal to Tangerine Savings");
				row(page, 564.3, "15 Nov 2025", null, "900.00", "12.50");
				left(page, 202.7, 569.7, "Account - 4000111222");
				if (strayLine) {
					left(page, 43.2, 585, "Something new");
				}
				row(page, 605, "30 Nov 2025", "Closing Balance", "0.00", "12.50");
				left(page, 43.2, 618, "Up to $100 of each cheque you deposit is available.");
				left(page, 283.2, 756.5, "Page 1 of 1");
			}
			document.save(file);
		}
		return file;
	}

	private static void row(PDPageContentStream page, double baseline, String date, String description,
			String amount, String balance) throws Exception {
		left(page, 43.2, baseline, date);
		if (description != null) {
			left(page, 202.7, baseline, description);
		}
		right(page, 490, baseline, amount);
		right(page, 570.7, baseline, balance);
	}

}
