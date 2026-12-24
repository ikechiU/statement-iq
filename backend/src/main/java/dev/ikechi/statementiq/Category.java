package dev.ikechi.statementiq;

/** What a transaction was for. */
public enum Category {

	PAY("Pay"), GOVERNMENT("Government payment"), OTHER_DEPOSIT("Other deposit"),
	OWN_TRANSFER("Transfer between accounts"), E_TRANSFER_IN("e-Transfer received"),
	E_TRANSFER_OUT("e-Transfer sent"), CARD_PAYMENT("Credit card payment"),
	HOUSING("Rent or mortgage"), UTILITIES("Utilities"), PHONE_INTERNET("Phone and internet"),
	INSURANCE("Insurance"), LOAN_PAYMENT("Loan payment"), PAYDAY_LOAN("Payday loan"),
	GROCERIES("Groceries"), EATING_OUT("Eating out"), TRANSPORT("Transport"), HEALTH("Health"),
	SHOPPING("Shopping"), ENTERTAINMENT("Entertainment"), TRAVEL("Travel"), GAMBLING("Gambling"),
	CASH("Cash withdrawal"), INTEREST("Interest"), BANK_FEE("Bank fee"), NSF("Returned payment"),
	UNKNOWN("Not recognized");

	private final String label;

	Category(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}
