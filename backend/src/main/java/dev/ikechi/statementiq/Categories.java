package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Category.*;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Sorts transactions with fixed rules, so the same statement always gives the same answer and every answer
 * can be explained. The first rule that matches wins, so the order matters.
 */
public final class Categories {

	private enum Direction {

		IN, OUT, EITHER

	}

	private record Rule(Category category, Direction direction, Pattern words) {
	}

	private static final List<Rule> RULES = List.of(
			// First, so that a person's name never matches another rule
			in(E_TRANSFER_IN, "E-?TRANSFER"), out(E_TRANSFER_OUT, "E-?TRANSFER"),
			// What an affordability check most needs to notice
			either(NSF, "NSF|NON.?SUFFICIENT FUNDS|INSUFFICIENT FUNDS|RETURNED (ITEM|PAYMENT|CHEQUE)"),
			either(PAYDAY_LOAN, "MONEY MART|CASH MONEY|PAY2DAY|ICASH|CASH 4 YOU|SPEEDY CASH|GODAY|MR\\.? PAYDAY|"
					+ "PAYDAY LOANS?"),
			either(GAMBLING, "OLG|PROLINE|PLAYNOW|PLAY ?ALBERTA|BET365|DRAFTKINGS|FANDUEL|POKERSTARS|BETMGM|"
					+ "THESCORE ?BET|CASINOS?|LOTTO|LOTTERY"),
			// Money in
			in(GOVERNMENT, "CANADA CHILD|CCB|CHILD TAX|GST|HST|TAX REFUND|CANADA (EI|CPP|OAS|PRO|RIT|FED)|"
					+ "EMPLOYMENT INSURANCE|OLD AGE SECURITY|CANADA PENSION|CANADA CARBON|CLIMATE ACTION|TRILLIUM|"
					+ "RECEIVER GENERAL|CRA"),
			in(PAY, "PAYROLL|SALARY|WAGES|PAY"),
			// Moving money
			out(CARD_PAYMENT, "(VISA|MASTERCARD|AMEX|AMERICAN EXPRESS|CREDIT CARD).*|MB-CREDIT CARD.*"),
			either(OWN_TRANSFER, "TANGERINE SAVINGS|SAVINGS ACCOUNT|(TRANSFER|TFR|MB-TRANSFER) (TO|FROM)"),
			either(CASH, "ABM WITHDRAWAL|ATM WITHDRAWAL|CASH WITHDRAWAL|CASH ADVANCE"),
			// Bills
			out(HOUSING, "RENT|MORTGAGE|PROPERTY MANAGEMENT|CONDO FEES?|BOARDWALK|MAINSTREET EQUITY"),
			out(INSURANCE, "INSURANCE|ASSURANCE|INTACT|AVIVA|DESJARDINS INS|SONNET|MANULIFE|SUN ?LIFE|CANADA LIFE|"
					+ "BELAIR(DIRECT)?|WAWANESA"),
			out(PHONE_INTERNET, "ROGERS|BELL (CANADA|MOBILITY)|TELUS|FIDO|KOODO|FREEDOM MOBILE|VIRGIN PLUS|SHAW|"
					+ "PUBLIC MOBILE|CHATR|LUCKY MOBILE|VIDEOTRON|SASKTEL|TEKSAVVY"),
			out(UTILITIES, "EPCOR|ENMAX|ATCO|DIRECT ENERGY|HYDRO|ENBRIDGE|FORTIS(BC|ALBERTA)?|SASKPOWER|TORONTO WATER|"
					+ "ALECTRA|UTILIT(Y|IES)"),
			out(LOAN_PAYMENT, "LOANS?|EASYFINANCIAL|GOEASY|FAIRSTONE|SPRING FINANCIAL|MOGO|NSLSC|STUDENT LOAN|"
					+ "AFFIRM|KLARNA|AFTERPAY|LEASE"),
			// Everyday spending. Names that hold another name come first: Uber Eats before Uber.
			either(EATING_OUT, "UBER ?\\*? ?EATS|SKIP ?THE ?DISHES|SKIPTHEDISH.*|DOORDASH|TIM HORTONS?|STARBUCKS|"
					+ "MCDONALD'?S?|SUBWAY|A ?& ?W|WENDY'?S|BURGER KING|KFC|POPEYES|PIZZA|DOMINO'?S|CHIPOTLE|"
					+ "HARVEY'?S|DAIRY QUEEN|SECOND CUP|RESTAURANT|CAFE|COFFEE|GRILL|SUSHI|SHAWARMA|BAKERY|PUB"),
			either(TRANSPORT, "COSTCO GAS|UBER|LYFT|PRESTO|TTC|TRANSLINK|COMPASS|ETS|ARC|CALGARY TRANSIT|TRANSIT|"
					+ "PETRO-?CANADA|SHELL|ESSO|HUSKY|CO-?OP GAS|CANADIAN TIRE GAS|MOBIL|ULTRAMAR|FAS GAS|GAS BAR|"
					+ "PARKING|IMPARK|INDIGO PARK|PARKPLUS|407 ?ETR"),
			either(GROCERIES, "LOBLAWS?|REAL CDN|SUPERSTORE|NO ?FRILLS|SOBEYS|SAFEWAY|FRESHCO|METRO|FOOD BASICS|"
					+ "SAVE.?ON.?FOODS|T ?& ?T|FARM BOY|LONGO'?S|WAL-?MART|WHOLE FOODS|COSTCO|CO-?OP|IGA|MAXI|"
					+ "PROVIGO|GROCER(Y|IES)?|SUPERMARKET|FOODS?|7.?ELEVEN|INSTACART"),
			either(HEALTH, "SHOPPERS|REXALL|LONDON DRUGS|PHARMA(CY|SAVE|PRIX)|JEAN COUTU|DENTAL|DENTIST|"
					+ "OPTOMETR.*|CLINIC|MEDICAL|PHYSIO.*"),
			either(ENTERTAINMENT, "NETFLIX|SPOTIFY|DISNEY ?PLUS|DISNEY ?\\+|CRAVE|PRIME VIDEO|YOUTUBE|APPLE\\.COM.*|"
					+ "CINEPLEX|LANDMARK CINEMAS?|STEAM.*|PLAYSTATION|XBOX|NINTENDO|TICKETMASTER|GOODLIFE.*"),
			either(TRAVEL, "AIR CANADA|WESTJET|FLAIR AIR.*|PORTER AIR.*|VIA RAIL|AIRBNB|EXPEDIA|BOOKING\\.COM|"
					+ "HOTELS?|MARRIOTT|HILTON|MOTEL"),
			either(SHOPPING, "AMAZON.*|AMZN.*|CANADIAN TIRE|DOLLARAMA|DOLLAR TREE|WINNERS|HOMESENSE|MARSHALLS|IKEA|"
					+ "BEST BUY|HOME DEPOT|LOWE'?S|RONA|STAPLES|SPORT ?CHEK|OLD NAVY|H ?& ?M|ZARA|UNIQLO|VALUE VILLAGE|"
					+ "TEMU.*|SHEIN.*|ETSY.*|EBAY.*|INDIGO|SEPHORA"),
			// The bank's own lines
			either(INTEREST, "INTEREST"),
			out(BANK_FEE, "FEES?|SERVICE CHARGES?|MONTHLY ACCOUNT"));

	/** CIBC's own spending categories, used when no rule knows the merchant. They are broader than ours. */
	private static final List<Rule> CARD_RULES = List.of(either(EATING_OUT, "RESTAURANTS?"),
			either(TRANSPORT, "TRANSPORTATION"), either(HEALTH, "HEALTH"),
			either(ENTERTAINMENT, "HOTEL.*ENTERTAINMENT.*"), either(SHOPPING, "RETAIL.*|HOME AND OFFICE.*|PERSONAL.*"));

	private Categories() {
	}

	public static Category of(Statement.Account account, Transaction transaction) {
		boolean card = account == Statement.Account.CREDIT_CARD;
		boolean categorized = card && !transaction.details().isEmpty();
		if (card && !categorized && transaction.amount().signum() > 0
				&& transaction.kind().toUpperCase(Locale.ROOT).contains("PAYMENT")) {
			return CARD_PAYMENT;
		}
		// On a card the kind is CIBC's category. "Retail and Grocery" must not make every shop a grocer.
		Category category = first(RULES, transaction,
				categorized ? transaction.details() : transaction.kind() + " " + transaction.details());
		if (category == null && categorized) {
			category = first(CARD_RULES, transaction, transaction.kind());
		}
		if (category != null) {
			return category;
		}
		return !card && transaction.amount().signum() > 0 ? OTHER_DEPOSIT : UNKNOWN;
	}

	private static Category first(List<Rule> rules, Transaction transaction, String text) {
		Direction direction = transaction.amount().signum() < 0 ? Direction.OUT : Direction.IN;
		String upper = text.toUpperCase(Locale.ROOT);
		return rules.stream().filter(rule -> rule.direction() == Direction.EITHER || rule.direction() == direction)
				.filter(rule -> rule.words().matcher(upper).find()).map(Rule::category).findFirst().orElse(null);
	}

	private static Rule in(Category category, String words) {
		return rule(category, Direction.IN, words);
	}

	private static Rule out(Category category, String words) {
		return rule(category, Direction.OUT, words);
	}

	private static Rule either(Category category, String words) {
		return rule(category, Direction.EITHER, words);
	}

	/** Whole words only, so that "PUB" is not found in "PUBLIC". */
	private static Rule rule(Category category, Direction direction, String words) {
		return new Rule(category, direction, Pattern.compile("(?<![A-Z0-9])(?:" + words + ")(?![A-Z0-9])"));
	}

}
