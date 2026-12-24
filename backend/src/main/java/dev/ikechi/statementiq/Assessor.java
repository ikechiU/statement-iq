package dev.ikechi.statementiq;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import dev.ikechi.statementiq.Assessment.Reason;

/**
 * Works out income, spending and risks from statements, and a score that can be explained line by line. The
 * points and limits are judgements, not taken from a lender or tested against real repayments.
 */
public final class Assessor {

	private static final double DAYS_IN_MONTH = 365.25 / 12;

	/** Money in under these is not a refund, so it does not reduce spending. */
	private static final Set<Category> NOT_REFUNDS = EnumSet.of(Category.INTEREST, Category.PAYDAY_LOAN,
			Category.GAMBLING, Category.CASH, Category.PAY, Category.GOVERNMENT, Category.OTHER_DEPOSIT,
			Category.E_TRANSFER_IN);

	/** Up to this many days, monthly pay may show only once. Over more, a deposit seen once is not regular. */
	private static final int TOO_SHORT_TO_REPEAT = 45;

	private static final Pattern ELECTRONIC = Pattern.compile("\\b(EFT|DIRECT DEPOSIT)\\b", Pattern.CASE_INSENSITIVE);

	/** Electronic deposits that are more likely the owner's own money than pay. */
	private static final Pattern OWN_MONEY = Pattern
			.compile("\\b(SCOTIABANK|TANGERINE|CIBC|RBC|ROYAL BANK|TD|BMO|SIMPLII|EQ BANK|WEALTHSIMPLE|QUESTRADE|PAYPAL)\\b");

	private Assessor() {
	}

	private record Entry(Statement statement, Transaction transaction, Category category) {

		BigDecimal amount() {
			return transaction.amount();
		}

	}

	/** A statement with a category for each of its transactions, in the same order. */
	public record Categorized(Statement statement, List<Category> categories) {

		static Categorized byRules(Statement statement) {
			return new Categorized(statement, statement.transactions().stream()
					.map(transaction -> Categories.of(statement.account(), transaction)).toList());
		}

	}

	public static Assessment assess(List<Statement> statements) {
		return assessCategorized(statements.stream().map(Categorized::byRules).toList());
	}

	public static Assessment assessCategorized(List<Categorized> given) {
		List<Categorized> distinct = given.stream().distinct().toList();
		List<Statement> statements = distinct.stream().map(Categorized::statement).toList();
		Map<String, Set<LocalDate>> days = new TreeMap<>();
		List<Entry> entries = new ArrayList<>();
		for (Categorized categorized : distinct) {
			Statement statement = categorized.statement();
			statement.from().datesUntil(statement.to().plusDays(1))
					.forEach(days.computeIfAbsent(statement.bank(), bank -> new HashSet<>())::add);
			for (int i = 0; i < statement.transactions().size(); i++) {
				entries.add(new Entry(statement, statement.transactions().get(i), categorized.categories().get(i)));
			}
		}
		boolean hasCard = statements.stream().anyMatch(s -> s.account() == Statement.Account.CREDIT_CARD);
		boolean hasChequing = statements.stream().anyMatch(s -> s.account() == Statement.Account.CHEQUING);

		Set<Entry> ownETransfers = ownETransfers(entries);
		Set<Entry> regular = regularDeposits(entries);
		List<Entry> likelyPay = entries.stream().filter(entry -> !regular.contains(entry))
				.filter(entry -> isLikelyPay(entry, entries, days)).toList();
		regular.addAll(likelyPay);
		List<Entry> income = entries.stream().filter(entry -> entry.category() == Category.PAY
				|| entry.category() == Category.GOVERNMENT || regular.contains(entry)).toList();
		List<Entry> spending = entries.stream().filter(entry -> isSpending(entry, hasCard))
				.filter(entry -> !ownETransfers.contains(entry)).toList();

		double monthlyIncome = monthly(income, days);
		double monthlySpending = -monthly(spending, days);
		double debt = -monthly(only(entries, Category.LOAN_PAYMENT, Category.PAYDAY_LOAN).stream()
				.filter(entry -> entry.amount().signum() < 0).toList(), days);
		double gambling = -monthly(only(entries, Category.GAMBLING).stream()
				.filter(entry -> entry.amount().signum() < 0).toList(), days);
		double owed = owed(statements, false);
		double owedBefore = owed(statements, true);

		List<Reason> reasons = new ArrayList<>();
		List<String> notes = new ArrayList<>();
		if (monthlyIncome > 0) {
			double spent = monthlySpending / monthlyIncome;
			if (spent > 0.75) {
				reasons.add(new Reason("Spending is " + percent(spent) + " of income",
						spent > 1 ? 30 : spent > 0.9 ? 20 : 10));
			}
			double repaid = debt / monthlyIncome;
			if (repaid > 0.2) {
				reasons.add(new Reason("Loan payments take " + percent(repaid) + " of income", repaid > 0.4 ? 20 : 10));
			}
			double gambled = gambling / monthlyIncome;
			if (gambled > 0.02) {
				reasons.add(new Reason("Gambling takes " + percent(gambled) + " of income", gambled > 0.1 ? 15 : 5));
			}
			if (owed > monthlyIncome) {
				reasons.add(new Reason("More is owed on cards than a month's income", 10));
			}
		}
		List<Entry> returned = only(entries, Category.NSF);
		int charged = (int) returned.stream().filter(entry -> entry.amount().signum() < 0).count();
		int bounced = Math.max(charged, returned.size() - charged); // a return and its fee are one event
		if (bounced > 0) {
			reasons.add(new Reason(count(bounced, "returned payment"), Math.min(25, 10 * bounced)));
		}
		int payday = only(entries, Category.PAYDAY_LOAN).size();
		if (payday > 0) {
			reasons.add(new Reason(count(payday, "payday loan transaction"), 20));
		}
		long overdrawn = entries.stream().filter(entry -> entry.statement().account() == Statement.Account.CHEQUING)
				.filter(entry -> entry.transaction().balance() != null && entry.transaction().balance().signum() < 0)
				.map(entry -> entry.statement().bank() + entry.transaction().date()).distinct().count();
		if (overdrawn > 0) {
			reasons.add(new Reason("Account overdrawn on " + count((int) overdrawn, "day") + " with activity", 10));
		}
		if (owed > owedBefore && owedBefore >= 0 && hasCard) {
			reasons.add(new Reason("The amount owed on cards went up", 5));
		}

		if (monthlyIncome <= 0) {
			notes.add("No pay, government payment or regular deposit was found, so there is no score.");
		}
		int shortest = days.values().stream().mapToInt(Set::size).min().orElse(0);
		if (shortest < 85) {
			notes.add("Based on as little as " + count(shortest, "day")
					+ " for an account. Three months of each gives a steadier answer.");
		}
		if (!overlap(days.values())) {
			notes.add("The statements cover different periods, so transfers between your accounts cannot be matched "
					+ "and the monthly amounts are only a rough guide.");
		}
		if (!likelyPay.isEmpty()) {
			notes.add(count(likelyPay.size(), "electronic deposit").replaceFirst("(deposits?)$", "$1 (EFT)")
					+ (likelyPay.size() == 1 ? " is" : " are")
					+ " counted as pay, although seen only once. Another month would confirm it.");
		}
		List<Entry> uncounted = only(entries, Category.OTHER_DEPOSIT).stream().filter(entry -> !regular.contains(entry))
				.toList();
		if (!uncounted.isEmpty()) {
			notes.add(count(uncounted.size(), "deposit") + ", " + money(monthly(uncounted, days))
					+ " a month, did not look regular and " + (uncounted.size() == 1 ? "is" : "are")
					+ " not counted as income.");
		}
		List<Entry> received = only(entries, Category.E_TRANSFER_IN).stream()
				.filter(entry -> !ownETransfers.contains(entry)).toList();
		if (!received.isEmpty()) {
			notes.add("e-Transfers received, " + money(monthly(received, days)) + " a month, are not counted as income.");
		}
		List<Entry> sent = spending.stream().filter(entry -> entry.category() == Category.E_TRANSFER_OUT).toList();
		if (!sent.isEmpty()) {
			notes.add("Spending includes " + money(-monthly(sent, days)) + " a month of e-Transfers sent.");
		}
		if (!hasCard && !only(entries, Category.CARD_PAYMENT).isEmpty()) {
			notes.add("Credit card payments are counted as spending. Add the card's statement to see what they paid for.");
		}
		if (!hasChequing) {
			notes.add("There is no chequing statement, so income cannot be seen.");
		}

		Integer score = monthlyIncome <= 0 ? null
				: Math.max(0, 100 - reasons.stream().mapToInt(Reason::points).sum());
		return new Assessment(cents(monthlyIncome), cents(monthlySpending), cents(debt), cents(owed), score,
				List.copyOf(reasons), List.copyOf(notes));
	}

	private static boolean isSpending(Entry entry, boolean hasCard) {
		if (entry.category() == Category.OWN_TRANSFER) {
			return false;
		}
		if (entry.category() == Category.CARD_PAYMENT) {
			// What the card bought is counted from the card's own statement when there is one
			return !hasCard && entry.amount().signum() < 0;
		}
		return entry.amount().signum() < 0 || !NOT_REFUNDS.contains(entry.category());
	}

	/** An e-Transfer that leaves one bank and reaches another within two days went between the owner's accounts. */
	private static Set<Entry> ownETransfers(List<Entry> entries) {
		Set<Entry> own = Collections.newSetFromMap(new IdentityHashMap<>()); // equal entries are separate
		for (Entry out : only(entries, Category.E_TRANSFER_OUT)) {
			entries.stream().filter(in -> in.category() == Category.E_TRANSFER_IN && !own.contains(in))
					.filter(in -> !in.statement().bank().equals(out.statement().bank()))
					.filter(in -> in.amount().compareTo(out.amount().negate()) == 0)
					.filter(in -> Math.abs(
							ChronoUnit.DAYS.between(out.transaction().date(), in.transaction().date())) <= 2)
					.findFirst().ifPresent(in -> {
						own.add(in);
						own.add(out);
					});
		}
		return own;
	}

	/** Deposits from one source, a week to a month apart, of similar size: pay that the bank does not call pay. */
	private static Set<Entry> regularDeposits(List<Entry> entries) {
		Map<String, List<Entry>> sources = only(entries, Category.OTHER_DEPOSIT).stream()
				.collect(Collectors.groupingBy(entry -> entry.statement().bank() + ":" + source(entry.transaction())));
		Set<Entry> regular = Collections.newSetFromMap(new IdentityHashMap<>()); // equal entries are separate
		sources.forEach((source, deposits) -> {
			TreeSet<LocalDate> dates = deposits.stream().map(entry -> entry.transaction().date())
					.collect(Collectors.toCollection(TreeSet::new));
			double least = deposits.stream().mapToDouble(entry -> entry.amount().doubleValue()).min().orElse(0);
			double most = deposits.stream().mapToDouble(entry -> entry.amount().doubleValue()).max().orElse(0);
			boolean spaced = dates.size() > 1;
			for (LocalDate date : dates) {
				LocalDate next = dates.higher(date);
				if (next != null) {
					long gap = ChronoUnit.DAYS.between(date, next);
					spaced &= gap >= 6 && gap <= 35;
				}
			}
			if (!source.endsWith(":") && spaced && least >= most / 2) {
				regular.addAll(deposits);
			}
		});
		return regular;
	}

	/** An electronic deposit from someone named, seen once in a period too short for monthly pay to repeat. */
	private static boolean isLikelyPay(Entry entry, List<Entry> entries, Map<String, Set<LocalDate>> days) {
		String source = source(entry.transaction());
		return entry.category() == Category.OTHER_DEPOSIT && !source.isEmpty()
				&& ELECTRONIC.matcher(entry.transaction().kind() + " " + entry.transaction().details()).find()
				&& !OWN_MONEY.matcher(source).find()
				&& days.get(entry.statement().bank()).size() <= TOO_SHORT_TO_REPEAT
				&& entries.stream().filter(other -> other.category() == Category.OTHER_DEPOSIT)
						.filter(other -> other.statement().bank().equals(entry.statement().bank()))
						.filter(other -> source(other.transaction()).equals(source)).count() == 1;
	}

	/** Who a deposit is from, without reference numbers. Empty when the bank does not say. */
	private static String source(Transaction transaction) {
		return (transaction.kind() + " " + transaction.details()).toUpperCase(Locale.ROOT)
				.replaceAll("\\b(EFT|DEPOSIT|FROM|DEP|DIRECT)\\b|[^A-Z ]", " ").replaceAll("\\s+", " ").strip();
	}

	private static List<Entry> only(List<Entry> entries, Category... categories) {
		Set<Category> wanted = Set.of(categories);
		return entries.stream().filter(entry -> wanted.contains(entry.category())).toList();
	}

	/** Each bank's amounts are averaged over the days its own statements cover, then added up. */
	private static double monthly(List<Entry> entries, Map<String, Set<LocalDate>> days) {
		return entries.stream().mapToDouble(entry -> entry.amount().doubleValue() * DAYS_IN_MONTH
				/ days.get(entry.statement().bank()).size()).sum();
	}

	/** What the first, or the latest, card statement of each bank says is owed. */
	private static double owed(List<Statement> statements, boolean first) {
		Map<String, Statement> cards = new TreeMap<>();
		statements.stream().filter(statement -> statement.account() == Statement.Account.CREDIT_CARD)
				.forEach(statement -> cards.merge(statement.bank(), statement,
						(a, b) -> a.to().isBefore(b.to()) == first ? a : b));
		return cards.values().stream()
				.mapToDouble(card -> (first ? card.opening() : card.closing()).negate().doubleValue()).sum();
	}

	private static boolean overlap(Collection<Set<LocalDate>> periods) {
		Set<LocalDate> shared = null;
		for (Set<LocalDate> period : periods) {
			if (shared == null) {
				shared = new HashSet<>(period);
			}
			else {
				shared.retainAll(period);
			}
		}
		return shared == null || !shared.isEmpty();
	}

	private static String count(int number, String thing) {
		return number + " " + thing + (number == 1 ? "" : "s");
	}

	private static String percent(double share) {
		return Math.round(share * 100) + "%";
	}

	static String money(double amount) {
		return String.format(Locale.CANADA, "$%,.2f", amount);
	}

	private static BigDecimal cents(double amount) {
		return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
	}

}
