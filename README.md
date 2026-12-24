# Statement IQ

**Reads Canadian bank statements, sorts every transaction and explains what their owner can afford. Fixed rules, no AI, and nothing stored.**

[![CI/CD](https://github.com/ikechiU/statement-iq/actions/workflows/ci-cd.yml/badge.svg?branch=main)](https://github.com/ikechiU/statement-iq/actions/workflows/ci-cd.yml)

![A made-up person's result: 75 out of 100, an average month, and the three reasons that lowered the score](docs/images/result.jpg)

## What it does

1. **Reads** the original PDF from online banking, by where the text sits on the page.
2. **Checks itself.** The transactions have to add up to the bank's own balances and totals. A statement that doesn't add up is refused, not guessed at.
3. **Sorts** each transaction into one of 25 categories with rules that can be read in [one file](backend/src/main/java/dev/ikechi/statementiq/Categories.java). Correct one, and the browser remembers it for that merchant.
4. **Scores** affordability from 0 to 100, with a reason for every point lost.
5. **Exports** the sorted transactions as a CSV, made in the browser.

| Bank | Account | Layout |
|---|---|---|
| Scotiabank | Chequing | [notes](docs/scotiabank.md) |
| Tangerine | Chequing | [notes](docs/tangerine.md) |
| CIBC | Credit card | [notes](docs/cibc-credit-card.md) |

Each reader was built from one statement's layout and checked against that real statement. Layouts it hasn't seen, such as an overdrawn account, may be refused. Scans and other banks are not supported.

The score is a guide. Its limits are judgements, not taken from a lender or tested against real repayments. It is not a credit score or a lending decision.

No statement to hand? The site has a made-up result in one click, and a made-up PDF to preview, download or upload.

## Privacy

- The PDF is read in memory and dropped. There is no account, no database and no analytics on what was uploaded.
- In production the container's disk is read-only, and Nginx is set not to write uploads to temporary files.
- Statement text is never logged. Error messages never quote a statement.
- Category corrections stay in the visitor's browser, with a link to forget them.
- The readers were built without anyone sharing a statement. [`./mask`](tools/mask/src/main/java/Mask.java) turns a PDF into its layout with the names, merchants and digits hidden, and only that was used.

Feedback is welcome at hello@ikechi.dev. Please don't attach a statement.

There are deliberately no accounts. Saving would mean holding other people's financial data, and a CSV they keep
themselves does the job without it.

## How it works

```
PDF -> words with positions -> bank's reader -> balance check -> categories -> income, risks, score
```

The server is stateless: `POST /api/statements` answers with the transactions, the browser holds them, and `POST /api/assessment` scores whatever the browser sends back, with its corrections.

A few details that took care:

- **PDFBox joins lines that are a few points apart,** which mixed a side column into the transactions. Words are rebuilt from single letters by exact baseline instead.
- **Tangerine prints no plus or minus signs.** The balance says which way the money went, and the amount still has to equal the change.
- **Paying a card isn't spending twice.** With the card's statement present, its purchases count and the payment doesn't.
- **Pay isn't always called pay.** Deposits from one source that repeat count as income. So does a single electronic deposit when the period is too short to repeat, and the result says so.

**Built with** Java 21, Spring Boot 4, Apache PDFBox, React, TypeScript, Vite, Tailwind CSS, Docker, Nginx and GitHub Actions.

## Run it

Needs Java 21 and Node 22.

```bash
cd backend && ./gradlew bootRun          # http://localhost:8080
cd frontend && npm ci && npm run dev     # http://localhost:5173
```

Tests: `./gradlew test` in `backend` and `tools/mask`; `npm test` in `frontend`. Every statement in them is made up. To run the app as in production:

```bash
docker compose -f deploy/e2e/docker-compose.yml up --build --wait
deploy/smoke.sh http://localhost:8098
```

### Tools for your own statements

They run on your computer only, and open windows so that nothing from a statement reaches the terminal (macOS or a Linux desktop).

| Command | What it does |
|---|---|
| `./mask <bank>` | Writes a layout with the contents hidden, to add or fix a bank |
| `./check <bank>` | Says only whether the balances match |
| `./review <bank>` | Shows the transactions and categories |
| `./assess` | Shows the score for several statements |

Deployment is described in [deploy/README.md](deploy/README.md).
