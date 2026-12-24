# Scotiabank chequing statement

Taken from the masked layout of one two-page statement. Positions are in points from the top left of a
612 x 792 page. No real names, merchants or amounts belong in this file.

## Page 1

- Summary: `Opening Balance on June 9, 9999`, `Minus total withdrawals`, `Plus total deposits`,
  `Closing Balance on June 99, 9999`, each with a `$` amount ending at 436. This is the only place in the
  text used for the year. (`Minus` and `Plus` are guesses from the masked shapes; the reader does not use them.)
- A side column of notices starts at 455. Its lines fall between the table's lines, so anything to the
  right of the Balance column is ignored.

## Transaction table, on every page

| Column | Where |
|---|---|
| Date | starts at 73, `Jun 9`, no year |
| Transactions | starts at 113 |
| Amounts withdrawn ($) | ends at 306 |
| Amounts deposited ($) | ends at 371 |
| Balance ($) | ends at 436 |

- Amounts end exactly where the `($)` above them ends, so the reader takes the columns from the heading on
  each page and has no fixed positions.
- First line of a transaction: date, kind (`Point of sale purchase`), one amount, balance.
- Second line, about 9 lower: the details. Some transactions have none.
- The first row is `Opening Balance`, the last is `Closing Balance`.
- A page that is not the last ends with `continued on next page`, starting at 336.

## Not seen yet

Overdrawn balances, a statement with no transactions, details longer than one line, savings accounts and
credit cards. The reader refuses a statement it does not understand; it does not guess.
