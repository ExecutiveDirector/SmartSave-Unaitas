# SmartSave Unaitas

Android prototype that tracks two income streams (M-Pesa and Equity) against a KSh 455,000 target.

## How it works
- Imports past SMS from `MPESA` and `EquityBank`, and picks up new ones as they arrive.
- Money received is income. Money sent to Unaitas counts toward the savings goal.
- Deposits count automatically; turn on "Ask before counting" in Profile to approve each one.
- Optional employer filters, savings calculator, 12-month report, reminders.
- Stores source, amount, time and a one-way fingerprint. SMS text is not saved.

## Install
Open the latest run under **Actions**, download the APK artifact, unzip it and install it on your phone.

This is a debug build for personal sideloading. Each CI build may be signed with a different key, so
updating can require uninstalling first, which erases saved deposits.

## Limits
- Check the sender IDs and parser against your own (redacted) alerts.
- Targets Android 15 (API 35).
- No money is moved. Google Play restricts SMS permissions.
