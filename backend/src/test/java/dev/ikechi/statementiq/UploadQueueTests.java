package dev.ikechi.statementiq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

class UploadQueueTests {

	private final UploadQueue queue = new UploadQueue(1, Duration.ofMillis(20));

	@Test
	void anUploadThatWaitsTooLongIsToldToComeBack() throws Exception {
		MockHttpServletResponse second = new MockHttpServletResponse();
		MockHttpServletResponse other = new MockHttpServletResponse();

		send("/api/statements", new MockHttpServletResponse(), (request, response) -> {
			send("/api/statements", second, (a, b) -> { });
			send("/api/sample", other, (a, b) -> { });
		});

		assertEquals(503, second.getStatus());
		assertEquals("30", second.getHeader("Retry-After"));
		assertEquals(200, other.getStatus());
	}

	@Test
	void aFailedUploadGivesItsTurnBack() throws Exception {
		assertThrows(ServletException.class, () -> send("/api/statements", new MockHttpServletResponse(), (a, b) -> {
			throw new ServletException("broken upload");
		}));

		MockHttpServletResponse next = new MockHttpServletResponse();
		send("/api/statements", next, (a, b) -> { });
		assertEquals(200, next.getStatus());
	}

	private void send(String path, MockHttpServletResponse response, FilterChain chain)
			throws java.io.IOException, ServletException {
		queue.doFilter(new MockHttpServletRequest("POST", path), response, chain);
	}

}
