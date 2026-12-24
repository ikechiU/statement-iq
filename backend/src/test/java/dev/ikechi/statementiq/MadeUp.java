package dev.ikechi.statementiq;

import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/** Writes the text of made-up statements, measured from the top left as the layout notes are. */
final class MadeUp {

	private static final PDFont FONT = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

	private MadeUp() {
	}

	static void right(PDPageContentStream page, double edge, double baseline, String text) throws Exception {
		left(page, edge - FONT.getStringWidth(text) / 1000 * 9, baseline, text);
	}

	static void left(PDPageContentStream page, double edge, double baseline, String text) throws Exception {
		page.beginText();
		page.setFont(FONT, 9);
		page.newLineAtOffset((float) edge, (float) (792 - baseline));
		page.showText(text);
		page.endText();
	}

}
