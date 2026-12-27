# AutoLedger

**Version 2.64** · Android · Jetpack Compose

AutoLedger is an on-device personal finance app that turns bank, card and wallet SMS messages into organized transactions. It combines automatic SMS tracking with
budgets, account balances, recurring bills and income, charts, exports and local backups.

Records stay on the phone. SMS parsing is performed locally and the app does not require an internet connection for finance tracking.

## Preview

The app uses a clean, Compose-based interface with wallet summaries, period filters, category breakdowns and an optional biometric app lock. Its animations are
short and follow the phone's animation setting. When the app opens, two cards slip into the wallet of its icon.

> A screenshot gallery can be added here when final app-store or device screenshots are available.

## Features

### Appearance and widgets

- Choose a theme, and set corners, spacing and shadows from Settings
- Home screen widgets: This month, Upcoming bills and Quick add
- Widgets follow the app's theme, and can hide amounts while App Lock is on

### Records and accounts

- Add, edit, transfer and delete transactions
- Track cash and bank wallets separately or view an all-wallet balance
- Use daily, weekly, monthly, 3-month, 6-month and yearly period views
- Filter transactions by text, type, category and account
- Show or hide the running balance
- Delete records for a whole period or a category
- Configure Indian or standard number formatting and decimal display

### Analysis

- View expense, income and account summaries
- Explore category breakdowns and spending trends
- Compare transfer activity between wallets
- Keep records visible for the selected period

### Budgets

- Set monthly category budgets
- Reorder categories by dragging
- Use budgeted-only totals
- View category details, daily averages and target spend
- Receive 9 AM reminders for upcoming bills and income
- See overdue items, and credit card bills from 7 days before they are due, when the app opens

### SMS tracking

- Scan the device SMS inbox for bank, UPI and wallet transactions, from the last month to all messages
- Parse messages entirely on-device
- Review and classify transactions
- Add card bills, other bills and newly registered e-mandates to Upcoming from their SMS
- Mark upcoming bills as paid when their payment is recorded or the biller confirms it, even for a slightly different amount or without the biller's name, with undo
- See what SMS added or marked paid in Upcoming with a NEW label
- Merge a credit card payment with the bank debit behind it into one transfer
- Review payment-like SMS that were skipped, and import or ignore them
- Add custom parser rules and keyword exclusions
- Use merchant-to-category rules
- Block unwanted senders or accounts
- Process newly received SMS automatically through the SMS receiver

### Backup and exports

- Back up records to a local file
- Restore records from a backup
- Export records as CSV, Excel or PDF
- Merge restore data without removing the current database

### Security

- Lock the app with fingerprint or supported face unlock
- Automatically re-lock when the app is backgrounded
- Store finance records in the app's private local database
- Revoke SMS permission from Android Settings at any time

## AutoLedger Pro

The first-day Pro trial unlocks Pro features automatically. Paid activation is available through UPI or an activation code.

| Plan | Duration | Listed price |
| --- | --- | ---: |
| Sachet Pass | 3 months | ₹39 |
| Annual Pass | 1 year | ₹149 |
| Lifetime License | One-time | ₹299 |

Pro unlocks:

- Inbox SMS auto-scanning
- Automatic background SMS tracking
- Merchant-to-category mapping
- Advanced record filters
- 3, 6 and 12-month analysis ranges
- Budgeted-only views and income targets
- Daily Pro backups
- Running-balance and detailed account tools
- SMS parser rules and parser configuration

Payment opens the device UPI app. Sachet and Annual passes expire, while the Lifetime License remains active.

## Privacy

AutoLedger is designed to keep financial data local:

- SMS messages are parsed on the device
- Transaction data is stored in a private Room database
- The app manifest removes internet and network-access permissions
- SMS access is used only for transaction detection
- Backups are local files unless the user chooses to move or share them

## Requirements

- Android 7.0 (API 24) or newer
- Android Studio with Android SDK 36
- JDK 17 or newer for the Gradle build
- SMS permission for SMS inbox scanning and automatic import
- Notification and exact-alarm permission for upcoming reminders

## Build locally

1. Open Android Studio.
2. Choose **Open** and select the repository root.
3. Let Gradle and Kotlin/KSP dependencies sync.
4. Build and run the `app` configuration on an emulator or Android device.

From the command line:

```bash
./gradlew :app:assembleDebug
```

The debug APK is generated under `app/build/outputs/apk/debug/`.

The published APK comes from `./gradlew :app:assembleRelease`, which is smaller and runs more smoothly. Without an upload key it is signed with the debug key, so it
installs over an earlier APK and keeps its data.

No `.env` file or Gemini API key is required by the current Android app.

## Technology

- Kotlin
- Jetpack Compose and Material 3
- AndroidX Room
- Kotlin Coroutines
- Android WorkManager
- BiometricPrompt
- Roborazzi and Robolectric tests
