package dev.ikechi.statementiq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

class SamplePdfTests {

	@Test
	void isReadBackExactlyAsItWasMadeUp() throws Exception {
		Statement expected = SamplePdf.statement();
		Statement read = Banks.read(SamplePdf.bytes());

		assertEquals(expected.transactions(), read.transactions());
		assertEquals(expected.from(), read.from());
		assertEquals(expected.to(), read.to());
		assertTrue(read.balances());
	}

	@Test
	void saysItIsNotReal() throws Exception {
		String text = PdfWords.read(SamplePdf.bytes()).stream().map(Word::text).collect(Collectors.joining(" "));

		assertTrue(text.startsWith("SAMPLE - NOT A REAL STATEMENT"));
		assertTrue(text.contains("Not issued by any bank"));
	}

}
