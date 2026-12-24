package dev.ikechi.statementiq;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StatementController.class)
class StatementControllerTests {

	@Autowired
	MockMvc mvc;

	@TempDir
	Path dir;

	@Test
	void readsWhatItCanAndSaysWhyNotForTheRest() throws Exception {
		ScotiabankTests scotiabank = new ScotiabankTests();
		scotiabank.dir = dir;
		byte[] good = Files.readAllBytes(scotiabank.pdf("1,204.50", "120.00", "scotiabank").toPath());
		byte[] wrong = Files.readAllBytes(scotiabank.pdf("1,204.51", "120.00", "scotiabank").toPath());
		byte[] other = Files.readAllBytes(scotiabank.pdf("1,204.50", "120.00", "example").toPath());

		mvc.perform(multipart("/api/statements").file(file(wrong)).file(file(good)).file(file(other))
				.file(file("Jordan Avery".getBytes())))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.statements", hasSize(1)))
				.andExpect(jsonPath("$.statements[0].bank").value("Scotiabank"))
				.andExpect(jsonPath("$.statements[0].transactions[0].category").value("E_TRANSFER_IN"))
				.andExpect(jsonPath("$.refused[*].file").value(org.hamcrest.Matchers.contains(0, 2, 3)))
				.andExpect(jsonPath("$.refused[0].reason", containsString("do not add up")))
				.andExpect(jsonPath("$.refused[1].reason", containsString("not a layout")))
				.andExpect(jsonPath("$.refused[2].reason").value("This is not a PDF we can open."));
	}

	@Test
	void theSampleCanBeSentBackAndCorrected() throws Exception {
		String sample = mvc.perform(get("/api/sample")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();

		assess(sample).andExpect(status().isOk()).andExpect(jsonPath("$.band").value("Manageable"))
				.andExpect(jsonPath("$.assessment.reasons[*].text",
						org.hamcrest.Matchers.hasItem("1 returned payment")));
		assess(sample.replace("\"PAY\"", "\"OWN_TRANSFER\"")).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment.score").doesNotExist())
				.andExpect(jsonPath("$.band").value("Not enough to score"));
	}

	@Test
	void theSamplePdfCanBeUploaded() throws Exception {
		byte[] pdf = mvc.perform(get("/api/sample.pdf")).andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "application/pdf")).andReturn().getResponse()
				.getContentAsByteArray();

		mvc.perform(multipart("/api/statements").file(file(pdf))).andExpect(status().isOk())
				.andExpect(jsonPath("$.statements", hasSize(1))).andExpect(jsonPath("$.refused", hasSize(0)));
	}

	@Test
	void theSampleAddsUp() {
		assertEquals(6, Sample.statements().size());
		assertTrue(Sample.statements().stream().allMatch(Statement::balances));
	}

	@Test
	void refusesAPeriodThatWouldTakeForeverToCount() throws Exception {
		assess("""
				[{"bank":"X","account":"CHEQUING","from":"0001-01-01","to":"9999-01-01","opening":0,"closing":0,
				"transactions":[]}]""").andExpect(status().isBadRequest());
		assess("[]").andExpect(status().isBadRequest());
	}

	private org.springframework.test.web.servlet.ResultActions assess(String statements) throws Exception {
		return mvc.perform(post("/api/assessment").contentType(MediaType.APPLICATION_JSON)
				.content("{\"statements\":" + statements + "}"));
	}

	private static MockMultipartFile file(byte[] content) {
		return new MockMultipartFile("files", "statement.pdf", "application/pdf", content);
	}

}
