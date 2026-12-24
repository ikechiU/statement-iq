# CIBC credit card statement

Taken from the masked layout of one four-page statement. Positions are in points from the top left of a
612 x 792 page. No real names, merchants or amounts belong in this file. Words marked * are guesses from the
masked shapes.

## Page 1

- Summary, left of 400: `Previous* balance`, `Total credits - $`, `Total charges* + $`, `Total balance = $`.
  Previous balance, less credits, plus charges, is the total balance. Another column starts at 414.

## Transactions

- Title: `Transactions from October 99 to November 99, 9999`. The first date has no year.
- `Your payments*`: transaction date, posting date, description, amount. Ends with a `Total` line.
- `Your new charges and credits*`: the same, with CIBC's own spend category before the amount. Rows come
  under a `Card* number` line and end with `Total for <card number>`.
- Table headings take two lines; the second is `date date Description ... Amount($)`.
- Some rows have a symbol at 109, between the dates and the description. It is ignored.
- No balance after each transaction. The check is the summary's totals and balances.

## How it is stored

What is owed is a negative balance, a charge is negative and a payment positive, so that a card reads the same
way as a chequing account.

## Not seen yet

Refunds (read as a charge with a minus sign), purchases in another currency, interest, fees, cash advances, a
second card, an overpaid balance, and tables that continue on another page. CIBC chequing accounts have a
different layout and are not read.
