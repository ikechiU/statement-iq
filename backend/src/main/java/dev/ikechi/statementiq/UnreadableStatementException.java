package dev.ikechi.statementiq;

/** The statement is not laid out as expected. The message never quotes the statement. */
public class UnreadableStatementException extends RuntimeException {

	public UnreadableStatementException(String message) {
		super(message);
	}

}
