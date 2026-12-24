package dev.ikechi.statementiq;

import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.LogManager;

import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * Shows an affordability score for one or more statements in a window, for their owner only. Saves nothing
 * and prints nothing from the statements.
 */
final class Assess {

	private Assess() {
	}

	public static void main(String[] args) {
		LogManager.getLogManager().reset(); // PDFBox's warnings could quote the file
		List<Statement> statements = new ArrayList<>();
		do {
			for (File pdf : choose()) {
				Statement statement = read(pdf);
				if (statement == null) {
					JOptionPane.showMessageDialog(null, pdf.getName() + " could not be read, or its balances do not match."
							+ " It is left out.", "Affordability", JOptionPane.WARNING_MESSAGE);
				}
				else {
					statements.add(statement);
				}
			}
		}
		while (JOptionPane.showConfirmDialog(null, "Statements read: " + statements.size() + ". Add more?",
				"Affordability", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION);
		if (statements.isEmpty()) {
			System.out.println("No statements to assess.");
			System.exit(1);
		}
		Assessment assessment = Assessor.assess(statements);
		SwingUtilities.invokeLater(() -> {
			JFrame frame = new JFrame("Affordability");
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.add(new JScrollPane(page(assessment)));
			frame.setSize(new Dimension(680, 620));
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
			frame.toFront();
		});
		System.out.println("Opened in a window. Close it when you are done.");
	}

	/** Null when the statement cannot be read or does not add up. */
	private static Statement read(File pdf) {
		try {
			Statement statement = Banks.read(pdf);
			return statement.balances() ? statement : null;
		}
		catch (Exception ex) {
			return null;
		}
	}

	private static File[] choose() {
		FileDialog dialog = new FileDialog((Frame) null, "Choose one or more statements", FileDialog.LOAD);
		dialog.setMultipleMode(true);
		dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".pdf"));
		dialog.setVisible(true);
		return dialog.getFiles();
	}

	/** Nothing here comes from the text of a statement: only amounts and counts. */
	static JEditorPane page(Assessment assessment) {
		StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif;margin:16px'>");
		html.append("<h1>").append(assessment.score() == null ? "" : assessment.score() + " out of 100: ")
				.append(assessment.band()).append("</h1><h2>An average month</h2><table cellpadding='3'>");
		row(html, "Income", Assessor.money(assessment.income().doubleValue()));
		row(html, "Spending", Assessor.money(assessment.spending().doubleValue()));
		row(html, "Loan payments, part of spending", Assessor.money(assessment.debtPayments().doubleValue()));
		row(html, "Owed on credit cards now", Assessor.money(assessment.cardDebt().doubleValue()));
		html.append("</table><h2>What lowered the score</h2>");
		if (assessment.reasons().isEmpty()) {
			html.append("<p>Nothing.</p>");
		}
		html.append("<table cellpadding='3'>");
		assessment.reasons().forEach(reason -> row(html, reason.text(), "-" + reason.points()));
		html.append("</table><h2>Before you rely on this</h2><ul>");
		assessment.notes().forEach(note -> html.append("<li>").append(note).append("</li>"));
		html.append("<li>This is a guide with limits we chose. It is not a credit score or a lending decision.</li>");
		JEditorPane page = new JEditorPane("text/html", html.append("</ul></body></html>").toString());
		page.setEditable(false);
		page.setCaretPosition(0);
		return page;
	}

	private static void row(StringBuilder html, String label, String value) {
		html.append("<tr><td>").append(label).append("</td><td align='right'><b>").append(value)
				.append("</b></td></tr>");
	}

}
