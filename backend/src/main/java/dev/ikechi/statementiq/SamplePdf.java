package dev.ikechi.statementiq;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;

/**
 * One of the made-up person's statements as a PDF, so a visitor can try the reading without their own.
 * It is laid out as docs/scotiabank.md describes, with no logo, and says on its face that it is not real.
 */
final class SamplePdf {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

	/** Where each amount column ends, and where the text columns start. */
	private static final float OUT = 306;
	private static final float IN = 371;
	private static final float BALANCE = 436;
	private static final float DATE = 73;
	private static final float DETAILS = 112.8f;

	private final PDFont regular = new PDType1Font(FontName.HELVETICA);
	private final PDFont bold = new PDType1Font(FontName.HELVETICA_BOLD);
	private final PDPageContentStream page;

	private SamplePdf(PDPageContentStream page) {
		this.page = page;
	}

	/** Made once, when first asked for. */
	private static final class Made {

		static final byte[] PDF = make(statement());

	}

	static byte[] bytes() {
		return Made.PDF.clone();
	}

	/** The month with a returned payment, so the score has something to explain. */
	static Statement statement() {
		return Sample.statements().stream()
				.filter(statement -> statement.account() == Statement.Account.CHEQUING).toList().get(1);
	}

	private static byte[] make(Statement statement) {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			document.getDocumentInformation().setTitle("Made-up sample statement");
			PDPage sheet = new PDPage();
			document.addPage(sheet);
			try (PDPageContentStream page = new PDPageContentStream(document, sheet)) {
				new SamplePdf(page).draw(statement);
			}
			document.save(out);
			return out.toByteArray();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private void draw(Statement statement) throws IOException {
		page.setNonStrokingColor(0.72f, 0.45f, 0.1f);
		page.addRect(0, 792 - 56, 612, 56);
		page.fill();
		page.setNonStrokingColor(1f, 1f, 1f);
		left(bold, 15, DATE, 26, "SAMPLE - NOT A REAL STATEMENT");
		left(regular, 9, DATE, 42, "Made up for trying Statement IQ. This person does not exist. Not issued by any bank.");
		page.setNonStrokingColor(0f, 0f, 0f);

		left(bold, 13, DATE, 92, "Made-up person");
		left(regular, 9, DATE, 108, "The layout follows a Scotiabank chequing statement, so the reader can be tested.");

		summary(150, "Opening Balance on " + DAY.format(statement.from()), statement.opening());
		summary(164, "Minus total withdrawals", total(statement, -1));
		summary(178, "Plus total deposits", total(statement, 1));
		summary(192, "Closing Balance on " + DAY.format(statement.to()), statement.closing());

		right(bold, OUT, 232, "Amounts");
		right(bold, IN, 232, "Amounts");
		left(bold, 9, DATE, 243, "Date");
		left(bold, 9, DETAILS, 243, "Transactions");
		right(bold, OUT, 243, "withdrawn ($)");
		right(bold, IN, 243, "deposited ($)");
		right(bold, BALANCE, 243, "Balance ($)");
		rule(249);

		float at = 263;
		row(at, SHORT_DAY.format(statement.from()), "Opening Balance", null, statement.opening());
		for (Transaction line : statement.transactions()) {
			at += 28;
			row(at, SHORT_DAY.format(line.date()), line.kind(), line.amount(), line.balance());
			left(regular, 8, DETAILS, at + 10, line.details());
		}
		at += 28;
		row(at, SHORT_DAY.format(statement.to()), "Closing Balance", null, statement.closing());
		rule(at + 6);
	}

	private static BigDecimal total(Statement statement, int sign) {
		return statement.transactions().stream().map(Transaction::amount).filter(amount -> amount.signum() == sign)
				.map(BigDecimal::abs).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private void summary(float at, String label, BigDecimal amount) throws IOException {
		left(regular, 9, DATE, at, label);
		right(regular, BALANCE, at, "$" + money(amount));
	}

	private void row(float at, String day, String kind, BigDecimal amount, BigDecimal balance) throws IOException {
		left(regular, 9, DATE, at, day);
		left(regular, 9, DETAILS, at, kind);
		if (amount != null) {
			right(regular, amount.signum() < 0 ? OUT : IN, at, money(amount.abs()));
		}
		right(regular, BALANCE, at, money(balance));
	}

	private void rule(float at) throws IOException {
		page.addRect(DATE, 792 - at, BALANCE - DATE, 0.5f);
		page.fill();
	}

	private void right(PDFont font, float edge, float at, String text) throws IOException {
		left(font, 9, edge - font.getStringWidth(text) / 1000 * 9, at, text);
	}

	private void left(PDFont font, float size, float x, float at, String text) throws IOException {
		page.beginText();
		page.setFont(font, size);
		page.newLineAtOffset(x, 792 - at);
		page.showText(text);
		page.endText();
	}

	private static String money(BigDecimal amount) {
		return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(amount);
	}

}
