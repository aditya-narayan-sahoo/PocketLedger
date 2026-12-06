# Pocket Ledger

Pocket Ledger is a personal INR expense tracker for Android 8 or newer. Copy `dist/PocketLedger.apk` to your phone and open it from Files. If prompted, allow Files to install the APK.

## Using the ledger

- Choose **Add expense** to record cash, UPI, wallet, card, bank or other spending. Enter the amount and purpose, then optionally add the merchant and adjust the date.
- In **Capture → Appearance**, choose **Light**, **Dark** or **Pitch Black**. The app remembers your choice.
- Open **Capture** to enable incoming SMS or Android notification access. Either source can work independently. Notification capture recognizes Google Pay, PhonePe, Paytm, BHIM, CRED and Amazon Pay.
- Open **Review** after a payment. Check the amount, merchant, method and date, enter the purpose and confirm. Dismiss unrelated alerts or duplicates. Only confirmed transactions appear in history and in the monthly total.
- For immediate review, allow Pocket Ledger to send notifications when Android asks. Each newly captured draft gets an alert with the amount and available merchant. Tap it to open that payment. Swiping the alert away keeps the draft in **Review**. Manage the alert channel under **Capture → Review alerts**.
- Use **Search** to find an expense by purpose, merchant or method. Tap a saved expense to edit or delete it.

Capture starts with new alerts after access is granted. The parser recognizes common English-language outgoing payment messages containing an INR amount. Providers can change their wording or hide notification details. An SMS and notification with the same recognized transaction reference and amount produce one draft. When references are missing, both can appear for review. Some Android versions restrict SMS or notification access for sideloaded apps. If Android blocks notification access, check the app's system info screen for **Allow restricted settings**.

## Device storage

Expenses, drafts and duplicate-detection identifiers are encrypted with AES-256-GCM in app-private storage. Android Keystore holds the encryption key. The app has no internet permission, uses no analytics, and disables backup. Clearing app storage, uninstalling or losing the phone means losing the ledger. To update the app while retaining records, install a newer APK signed with the same key over the existing installation.

## Building the APK

On Windows, set `JAVA_HOME` to JDK 21 and `ANDROID_HOME` to an Android SDK with platform 36 and build tools 36.0.0. Run `package-release.ps1` to build, sign and verify the release APK. The script retains the signing key and a Windows-user-protected password in `%LOCALAPPDATA%\PocketLedgerSigning` for subsequent releases. The release signing key is separate from each phone's ledger encryption key.
