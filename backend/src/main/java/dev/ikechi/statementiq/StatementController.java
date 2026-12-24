package dev.ikechi.statementiq;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Reads and assesses statements. Nothing is stored or logged, and no answer may be cached. */
@RestController
@RequestMapping("/api")
class StatementController {

	private static final int MOST_FILES = 12;

	/** @param refused the files that could not be read, by their position in the upload */
	record Upload(List<StatementView> statements, List<Refused> refused) {
	}

	record Refused(int file, String reason) {
	}

	record AssessmentRequest(@NotEmpty @Size(max = 60) List<@NotNull @Valid StatementView> statements) {
	}

	record AssessmentView(Assessment assessment, String band) {
	}

	record CategoryView(Category code, String label) {
	}

	@PostMapping("/statements")
	ResponseEntity<Upload> read(@RequestParam("files") List<MultipartFile> files) throws IOException {
		if (files.size() > MOST_FILES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose up to " + MOST_FILES + " files at a time.");
		}
		List<StatementView> statements = new ArrayList<>();
		List<Refused> refused = new ArrayList<>();
		for (int i = 0; i < files.size(); i++) {
			try {
				Statement statement = Banks.read(files.get(i).getBytes());
				if (statement.balances()) {
					statements.add(StatementView.of(statement));
				}
				else {
					refused.add(new Refused(i, "The transactions do not add up to the balances, so the reading cannot be trusted."));
				}
			}
			catch (UnreadableStatementException ex) {
				refused.add(new Refused(i, ex.getMessage()));
			}
			catch (InvalidPasswordException ex) {
				refused.add(new Refused(i, "The PDF is locked with a password."));
			}
			catch (IOException | RuntimeException ex) {
				// The library's message could quote the file, so it is neither shown nor logged
				refused.add(new Refused(i, "This is not a PDF we can open."));
			}
		}
		return fresh(new Upload(statements, refused));
	}

	@PostMapping("/assessment")
	ResponseEntity<AssessmentView> assess(@RequestBody @Valid AssessmentRequest request) {
		Assessment assessment = Assessor
				.assessCategorized(request.statements().stream().map(StatementView::categorized).toList());
		return fresh(new AssessmentView(assessment, assessment.band()));
	}

	@GetMapping("/sample")
	List<StatementView> sample() {
		return Sample.statements().stream().map(StatementView::of).toList();
	}

	/** A made-up statement to look at, save, or upload. */
	@GetMapping(path = "/sample.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	ResponseEntity<byte[]> samplePdf() {
		return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"sample-statement.pdf\"")
				.body(SamplePdf.bytes());
	}

	@GetMapping("/categories")
	List<CategoryView> categories() {
		return Arrays.stream(Category.values()).map(category -> new CategoryView(category, category.label())).toList();
	}

	private static <T> ResponseEntity<T> fresh(T body) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
	}

}
