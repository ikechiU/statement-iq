package dev.ikechi.statementiq;

import java.io.File;
import java.util.logging.LogManager;

/**
 * Tries the reader on a real statement and says only whether it worked. Runs on this computer, saves
 * nothing, and never prints anything from the statement.
 */
final class Check {

	private Check() {
	}

	public static void main(String[] args) {
		LogManager.getLogManager().reset(); // PDFBox's warnings could quote the file
		File pdf = Banks.statement("check", args);
		if (pdf == null) {
			System.out.println("Nothing chosen.");
			System.exit(1);
		}
		String result = result(args[0], pdf);
		System.out.println(result);
		System.exit(result.equals("Balances match.") ? 0 : 1);
	}

	static String result(String bank, File pdf) {
		try {
			return Banks.read(bank, pdf).balances() ? "Balances match." : "Balances don't match.";
		}
		catch (Exception ex) {
			return "Could not read it.";
		}
	}

}
