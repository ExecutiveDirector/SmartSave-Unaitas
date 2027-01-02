# SmartSave Unaitas

Android savings companion for two income streams, Unaitas deposits, annual goals, reports, reminders and SMS import.

## Green Spoon / Job 1
- Job 1 counts only Green Spoon Ltd transfers explicitly marked as via Openfloat.
- A PesaPal M-Pesa confirmation is matched to the Openfloat notice by its M-Pesa reference; both messages count as one payment.
- PesaPal confirmations without a matching Green Spoon Openfloat notice remain pending and are excluded from the Job 1 total.
- Ordinary M-Pesa deposits are not classified as Green Spoon income.
- Older imported M-Pesa records remain unverified until the user selects **Verify Green Spoon**.

## Savings estimate
The Home screen estimates available savings from confirmed Green Spoon income after bike loan, rent, food, electricity, airtime and a cash reserve. Expense amounts are editable in Profile. Monthly expenses are prorated over 4.345 weeks. The estimate is not a transfer to Unaitas.

## Advisor
- A 0-100 money health score, prioritised tips, a weekly-savings simulator and tappable cash-flow charts.
- Fixed rules run on the phone. This is general guidance, not licensed financial advice.

## Other features
- Equity income remains a separate stream.
- Money sent to Unaitas counts toward the savings goal, not income.
- Historical SMS scan, optional approval before counting, 12-month reports, savings calculator and reminders.
- Stores source, amount, time and a one-way transaction fingerprint. SMS message text is not saved.

## Install and update
Download the `SmartSave-Unaitas-updatable` artifact from the latest run on `main`, extract it and open the APK.

Updates install over the old app when built with the permanent key (repository secrets `KEYSTORE_BASE64` and
`KEYSTORE_PASSWORD`). Keep a private backup of that key. Never commit it: this repository is public.
An artifact named `temporary-key` cannot update an installed app.

## Limits
- Android SMS permissions are sensitive and Google Play restricts their use.
- The app does not move money or request a PIN, OTP or password.
