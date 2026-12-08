# Pocket Ledger

A personal Android expense tracker for INR payments. Record cash by hand, capture outgoing UPI and bank alerts, and decide which payments belong in your ledger. Your monthly total includes confirmed expenses only.

**[Download the signed APK from GitHub Releases](https://github.com/aditya-narayan-sahoo/PocketLedger/releases/latest)** · Android 8.0 or newer

## Install or update

Choose **PocketLedger-arm64.apk** for a modern 64-bit ARM phone. **PocketLedger.apk** is the universal download for other Android processors or when you are unsure. Both contain the same offline receipt scanner. Copy the APK to your phone and open it from Files. For an existing installation, choose **Update** to keep your ledger. Uninstalling or clearing app storage erases it.

## Using Pocket Ledger

| Screen | What you can do |
| --- | --- |
| Ledger | Add cash, UPI, wallet, card, bank or other expenses. Search by purpose, merchant or method. Tap an entry to edit its details. |
| Review | Check a captured or imported amount, merchant, date and payment method. Add a purpose, then confirm or dismiss the draft. |
| Capture | Check notification access, choose a receipt image, paste payment text, or enter an expense manually. |
| Settings (top-right gear) | Choose the theme and accent palette, configure capture and review alerts, or transfer expenses using CSV. |

Choose **Light**, **Dark** or **Pitch Black** under **Settings → Appearance**. To review a payment as soon as it is captured, allow Pocket Ledger to send notifications. Tapping a review alert opens that payment. Swiping it away keeps the draft available in Review.

The default accent follows the Android system palette on Android 12 and newer, and uses the platform theme accent on earlier versions. Pick Ocean, Violet, Rose, Amber or Jade in Appearance to personalize the spending card, payment-method breakdown, buttons and navigation.

## Capture a UPI payment without an SMS

1. In your UPI app and in Android settings, enable the app’s outgoing transaction notifications.
2. In Pocket Ledger, open **Settings → Payment notifications → Manage notification access** and enable Pocket Ledger.
3. After a payment, open its review alert or the **Review** tab. Capture works at any positive supported INR amount, including payments under ₹500, when the app posts a recognizable outgoing transaction alert.

Supported notification sources are Google Pay, PhonePe, Paytm, BHIM, CRED and Amazon Pay. Bank debit SMS capture is optional and works independently. Android may require **Allow restricted settings** in Pocket Ledger’s app info for sideloaded apps.

Capture reads new alerts. A success screen inside a payment app alone cannot trigger capture. If a payment is missing, use **Capture → Paste receipt**, enter it manually, or import a CSV. Recognition depends on English-language wording and visible amounts. Matching transaction references and amounts suppress duplicate alerts. Without a shared reference, two drafts can appear for review.

For a silent **PhonePe UPI Lite** payment, open the transaction in PhonePe history and use its share action, if available. Choose **Pocket Ledger** for a text or image receipt. You can also choose a saved screenshot under **Capture → Choose receipt image**. Image text recognition runs on the device using a bundled model. Check the amount, recipient, payment method and date, then tap **Add to Review**. If recognition misses a field, enter it alongside the image. For older receipts the date initially shows today.


## Work with your data in Excel

**Export.** Open **Settings → Export CSV** and choose a destination, such as Downloads. Copy the file to your PC and open it in Excel. The UTF-8 CSV includes the date, time with UTC offset, decimal INR amount, method, purpose, merchant, review status, source and record ID. Filter **Status** to **Confirmed** before totaling spending. The exported file is readable outside the app and should be stored privately.

**Import.** Save your sheet as **CSV UTF-8 (comma delimited)**, copy it to the phone, then choose **Settings → Import CSV for review**. Each new row becomes a draft, even if its CSV status says Confirmed. Imported drafts appear in Review together without generating an alert per row.

```csv
Date,Amount,Method,Purpose,Merchant
2026-12-08,45.50,UPI,Evening tea,Corner Tea
2026-12-08,320.00,Cash,Weekly groceries,"Market, East Gate"
```

- **Date** and **Amount** are required. Use `YYYY-MM-DD` and positive INR amounts with up to two decimal places. Use plain numbers without a currency symbol or thousands separators.
- **Method**, **Purpose** and **Merchant** are optional. A blank method becomes Other. A blank purpose can be filled in during review. Headers are case-insensitive and may be reordered.
- Keep exported IDs when moving data between devices. IDs already in the destination ledger or Review are skipped. Without IDs, importing the exact same file again skips rows still present. An edited file without IDs can produce new drafts.
- Imports are validated before saving. If a row is invalid, fix the reported row and retry. Each file supports up to 10,000 expenses and 8 MiB.

## Storage and permissions

Expenses and drafts live in app-private storage encrypted with AES-256-GCM. Android Keystore holds the key. Pocket Ledger has no internet permission, analytics or automatic backup. Raw messages are processed for payment details. CSV files you explicitly export sit outside the encrypted ledger.

## Build from source

On Windows, set `JAVA_HOME` to JDK 21 and `ANDROID_HOME` to an Android SDK with platform 36 and build tools 36.0.0. Run `package-release.ps1` to build and verify `dist/PocketLedger.apk`. The script stores your signing key and Windows-user-protected password in `%LOCALAPPDATA%\PocketLedgerSigning`. A locally generated key signs a separate build and cannot update an installation signed by the published release key.
