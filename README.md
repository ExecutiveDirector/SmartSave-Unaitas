# SmartSave Unaitas

Android prototype that tracks two income streams (M-Pesa and Equity) against a KSh 455,000 target.

## How it works
- Reads new SMS from the sender IDs `MPESA` and `EquityBank` / `Equity Bank`.
- A detected deposit counts only after you tap **Count it**.
- Stores source, amount and time. SMS text is not saved.

## Install
Open the latest run under **Actions**, download the APK artifact, unzip it and install it on your phone.

This is a debug build for personal sideloading. Each CI build may be signed with a different key, so
updating can require uninstalling first, which erases saved deposits.

## Limits
- Check the sender IDs and parser against your own (redacted) alerts.
- Targets Android 15 (API 35).
- No money is moved. Google Play restricts SMS permissions.
