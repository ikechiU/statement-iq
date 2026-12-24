package dev.ikechi.statementiq;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Uploads are held in memory, so only a couple are read at once and the rest wait. It runs before anything
 * reads the upload; otherwise a few large ones together would use up the server's memory.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class UploadQueue extends OncePerRequestFilter {

	private final Semaphore turns;
	private final Duration patience;

	@Autowired
	UploadQueue() {
		this(2, Duration.ofSeconds(15));
	}

	UploadQueue(int atOnce, Duration patience) {
		this.turns = new Semaphore(atOnce, true);
		this.patience = patience;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().equals("/api/statements");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		boolean turn = false;
		try {
			turn = turns.tryAcquire(patience.toMillis(), TimeUnit.MILLISECONDS);
			if (!turn) {
				response.setHeader("Retry-After", "30");
				response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
				return;
			}
			chain.doFilter(request, response);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
		}
		finally {
			if (turn) {
				turns.release();
			}
		}
	}

}
