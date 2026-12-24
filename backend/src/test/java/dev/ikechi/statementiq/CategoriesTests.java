package dev.ikechi.statementiq;

import static dev.ikechi.statementiq.Statement.Account.CHEQUING;
import static dev.ikechi.statementiq.Statement.Account.CREDIT_CARD;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Made-up transactions, worded as the three banks word them. */
class CategoriesTests {

	@ParameterizedTest
	@CsvSource(quoteCharacter = '"', textBlock = """
			Deposit, 10020030 Free Interac E-Transfer, 50, E_TRANSFER_IN
			Withdrawal, 10020030 Free Interac E-Transfer, -50, E_TRANSFER_OUT
			INTERAC e-Transfer To: Penny Casinova, "", -50, E_TRANSFER_OUT
			INTERAC e-Transfer To: Shell Casino, "", -50, E_TRANSFER_OUT
			Internet Deposit from Tangerine Savings Account - 4000111222, "", 50, OWN_TRANSFER
			Scheduled Internet Withdrawal to Tangerine Savings Account - 4000111222, "", -50, OWN_TRANSFER
			EFT Deposit from NORTHWIND INC., "", 900, OTHER_DEPOSIT
			Payroll dep., Northwind Inc., 900, PAY
			Deposit, CANADA CHILD BENEFIT, 300, GOVERNMENT
			ABM withdrawal, The Corner #1 Edmonton AB, -40, CASH
			Point of sale purchase, Fpos Tim Hortons #1234 Edmonton ABCA, -4, EATING_OUT
			Point of sale purchase, Fpos Uber Eats Toronto ONCA, -30, EATING_OUT
			Point of sale purchase, Uber Trip Toronto ONCA, -30, TRANSPORT
			Point of sale purchase, Costco Gas W99 Edmonton ABCA, -60, TRANSPORT
			Point of sale purchase, Public Mobile Edmonton ABCA, -30, PHONE_INTERNET
			Point of sale purchase, Fictional Place Edmonton ABCA, -30, UNKNOWN
			Bill payment, CIBC VISA, -500, CARD_PAYMENT
			Service charge, NSF fee, -45, NSF
			Service charge, Monthly fee, -5, BANK_FEE
			Withdrawal, MONEY MART #12, -200, PAYDAY_LOAN
			Point of sale purchase, PLAYALBERTA.CA, -20, GAMBLING
			""")
	void chequing(String kind, String details, String amount, Category expected) {
		assertEquals(expected, category(CHEQUING, kind, details, amount));
	}

	@ParameterizedTest
	@CsvSource(quoteCharacter = '"', textBlock = """
			PAYMENT THANK YOU/PAIEMENT MERCI, "", 1000, CARD_PAYMENT
			Retail and Grocery, COSTCO WHOLESALE W123 EDMONTON AB, -150, GROCERIES
			Retail and Grocery, COSTCO WHOLESALE W123 EDMONTON AB, 50, GROCERIES
			Retail and Grocery, FICTIONAL SHOP EDMONTON AB, -20, SHOPPING
			Transportation, COSTCO GAS W123 EDMONTON AB, -60, TRANSPORT
			Restaurants, FICTIONAL PLACE EDMONTON AB, -20, EATING_OUT
			Professional and Financial Services, FICTIONAL OFFICE, -20, UNKNOWN
			""")
	void creditCard(String kind, String details, String amount, Category expected) {
		assertEquals(expected, category(CREDIT_CARD, kind, details, amount));
	}

	@Test
	void namesInsideOtherWordsDoNotCount() {
		assertEquals(Category.UNKNOWN, category(CHEQUING, "Point of sale purchase", "Parental Shellac Etsuko", "-9"));
	}

	private static Category category(Statement.Account account, String kind, String details, String amount) {
		return Categories.of(account, new Transaction(LocalDate.of(2026, 1, 5), kind, details,
				new BigDecimal(amount), null));
	}

}
