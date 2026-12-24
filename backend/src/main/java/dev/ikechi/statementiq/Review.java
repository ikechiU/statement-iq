package dev.ikechi.statementiq;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.logging.LogManager;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

/**
 * Shows a statement's transactions and their categories in a window, for its owner only. Saves nothing and
 * prints nothing from the statement.
 */
final class Review {

	private static final List<String> COLUMNS = List.of("Date", "Category", "Description", "Amount");
	private static final int[] WIDTHS = { 90, 180, 480, 90 };

	private Review() {
	}

	public static void main(String[] args) {
		LogManager.getLogManager().reset(); // PDFBox's warnings could quote the file
		File pdf = Banks.statement("review", args);
		if (pdf == null) {
			System.out.println("Nothing chosen.");
			System.exit(1);
		}
		try {
			Statement statement = Banks.read(args[0], pdf);
			SwingUtilities.invokeLater(() -> {
				JFrame frame = new JFrame("Statement review");
				frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
				frame.add(panel(statement));
				frame.pack();
				frame.setLocationRelativeTo(null);
				frame.setVisible(true);
				frame.toFront();
			});
			System.out.println("Opened in a window. Close it when you are done.");
		}
		catch (Exception ex) {
			System.out.println("Could not read it.");
			System.exit(1);
		}
	}

	static JPanel panel(Statement statement) {
		List<Transaction> transactions = statement.transactions();
		List<Category> categories = transactions.stream()
				.map(transaction -> Categories.of(statement.account(), transaction)).toList();
		long unknown = categories.stream().filter(category -> category == Category.UNKNOWN).count();
		JTable table = new JTable(new AbstractTableModel() {
			@Override
			public int getRowCount() {
				return transactions.size();
			}

			@Override
			public int getColumnCount() {
				return COLUMNS.size();
			}

			@Override
			public String getColumnName(int column) {
				return COLUMNS.get(column);
			}

			@Override
			public Class<?> getColumnClass(int column) {
				return column == 0 ? LocalDate.class : column == 3 ? BigDecimal.class : String.class;
			}

			@Override
			public Object getValueAt(int row, int column) {
				Transaction transaction = transactions.get(row);
				return switch (column) {
					case 0 -> transaction.date();
					case 1 -> categories.get(row).label();
					case 2 -> (transaction.kind() + " " + transaction.details()).strip();
					default -> transaction.amount();
				};
			}
		});
		for (int column = 0; column < WIDTHS.length; column++) {
			table.getColumnModel().getColumn(column).setPreferredWidth(WIDTHS[column]);
		}
		table.setAutoCreateRowSorter(true);
		table.setRowHeight(24);
		JLabel summary = new JLabel("%d transactions, %d not recognized. %s".formatted(transactions.size(), unknown,
				statement.balances() ? "Balances match." : "Balances don't match."));
		summary.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		JPanel panel = new JPanel(new BorderLayout());
		panel.setPreferredSize(new Dimension(860, 560));
		panel.add(summary, BorderLayout.NORTH);
		panel.add(new JScrollPane(table), BorderLayout.CENTER);
		return panel;
	}

}
