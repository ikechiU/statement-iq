import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MaskTest {

	@Test
	void keepsHeadingsAndHidesTheRest() {
		assertEquals("Opening Balance: $9,999.99", Mask.mask("Opening Balance: $1,234.56"));
		assertEquals("Mar 99", Mask.mask("Mar 03"));
		assertEquals("Interac e-Transfer Xxxxxx X'Xxxxx", Mask.mask("Interac e-Transfer Jordan O'Avery"));
		assertEquals("99999-99 999-9999", Mask.mask("12345-67 890-1234"));
		assertEquals("Xxx?x", Mask.mask("Zo\u00e9\u2019s"));
	}

	@Test
	void aWholeStatementGivesPositionsAndNothingPersonal(@TempDir Path dir) throws Exception {
		File pdf = dir.resolve("made-up.pdf").toFile();
		try (PDDocument document = new PDDocument()) {
			PDPage page = new PDPage();
			document.addPage(page);
			document.getDocumentInformation().setAuthor("Jordan Avery");
			try (PDPageContentStream content = new PDPageContentStream(document, page)) {
				write(content, 50, 740, "Jordan Avery");
				write(content, 50, 725, "14 Maple Street, Edmonton");
				write(content, 50, 700, "Date");
				write(content, 120, 700, "Description");
				write(content, 480, 700, "Balance");
				write(content, 50, 680, "Mar 03");
				write(content, 120, 680, "GROCER 8841");
				write(content, 480, 680, "2,817.43");
			}
			document.save(pdf);
		}

		String layout = Mask.layout(pdf);

		for (String secret : new String[] { "Jordan", "Avery", "Maple", "Edmonton", "GROCER", "8841", "2,817.43", "14" }) {
			assertFalse(layout.lines().anyMatch(line -> line.replaceFirst("^(\\s+\\S+){4} ", "").contains(secret)), secret);
		}
		assertTrue(layout.contains("page 1, 612 x 792"));
		assertTrue(layout.lines().anyMatch(line -> line.startsWith("  480.0 ") && line.endsWith(" Balance")), layout);
		assertTrue(layout.lines().anyMatch(line -> line.startsWith("  480.0 ") && line.endsWith(" 9,999.99")), layout);
	}

	@Test
	void reportsWhatStayedReadable() {
		assertEquals("4 words: 2 hidden, 2 left readable. The readable ones are: balance, june.",
				Mask.report("left right baseline size text\npage 1, 612 x 792\n  1.0 2.0 3.0 9.0 June\n"
						+ "  1.0 2.0 3.0 9.0 Xxxxx\n  1.0 2.0 3.0 9.0  \n  1.0 2.0 3.0 9.0 \n  1.0 2.0 3.0 9.0 Balance 9.99\n"));
	}

	private static void write(PDPageContentStream content, float x, float y, String text) throws Exception {
		content.beginText();
		content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
		content.newLineAtOffset(x, y);
		content.showText(text);
		content.endText();
	}

}
