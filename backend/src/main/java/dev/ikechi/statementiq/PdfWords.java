package dev.ikechi.statementiq;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Every word in a PDF, with its position. PDFBox's own lines are not used: it joins lines that are a few
 * points apart, which mixes a statement's side column into its transactions.
 */
final class PdfWords {

	/** A gap wider than this share of the font size starts a new word. A space is about a quarter. */
	private static final double GAP = 0.15;

	private static final int MOST_PAGES = 40;

	private PdfWords() {
	}

	private record Glyph(int page, double left, double right, double baseline, double size, String text) {
	}

	static List<Word> read(File pdf) throws IOException {
		return read(Files.readAllBytes(pdf.toPath()));
	}

	static List<Word> read(byte[] pdf) throws IOException {
		List<Glyph> glyphs = new ArrayList<>();
		try (PDDocument document = Loader.loadPDF(pdf)) {
			if (document.getNumberOfPages() > MOST_PAGES) {
				throw new UnreadableStatementException("The PDF has too many pages to be a monthly statement.");
			}
			PDFTextStripper stripper = new PDFTextStripper() {
				@Override
				protected void processTextPosition(TextPosition at) {
					glyphs.add(new Glyph(getCurrentPageNo(), at.getXDirAdj(), at.getXDirAdj() + at.getWidthDirAdj(),
							at.getYDirAdj(), at.getFontSizeInPt(), at.getUnicode()));
				}
			};
			stripper.getText(document);
		}
		glyphs.sort(Comparator.comparingInt(Glyph::page).thenComparingDouble(Glyph::baseline));
		List<Word> words = new ArrayList<>();
		List<Glyph> line = new ArrayList<>();
		for (Glyph glyph : glyphs) {
			if (!line.isEmpty() && (glyph.page() != line.getFirst().page()
					|| glyph.baseline() - line.getFirst().baseline() >= 1)) {
				split(line, words);
				line.clear();
			}
			line.add(glyph);
		}
		split(line, words);
		return words;
	}

	private static void split(List<Glyph> line, List<Word> words) {
		line.sort(Comparator.comparingDouble(Glyph::left));
		List<Glyph> word = new ArrayList<>();
		for (Glyph glyph : line) {
			if (glyph.text().isBlank()) {
				add(word, words);
				continue;
			}
			if (!word.isEmpty() && glyph.left() - word.getLast().right() > GAP * glyph.size()) {
				add(word, words);
			}
			word.add(glyph);
		}
		add(word, words);
	}

	private static void add(List<Glyph> word, List<Word> words) {
		if (word.isEmpty()) {
			return;
		}
		words.add(new Word(word.getFirst().page(), word.getFirst().left(), word.getLast().right(),
				word.getFirst().baseline(), String.join("", word.stream().map(Glyph::text).toList())));
		word.clear();
	}

}
