package local.pocketledger;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PaymentParser {
    private static final String MONEY = "(?:₹|\\bINR\\.?|\\bRs\\.?)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)(?!\\d|[.,]\\d)";
    private static final String VERB = "\\b(?:paid|sent|debited|spent|transferred|charged)\\b";
    private static Pattern pattern(String s) { return Pattern.compile(s, Pattern.CASE_INSENSITIVE); }
    private static final Pattern SKIP = pattern("\\b(?:otp|failed|declined|unsuccessful|pending|requested|request|refund(?:ed)?|reversed|cashback|credited|received|collect|mandate|due|scheduled|reminder|will be|win|offer)\\b");
    private static final Pattern AFTER = pattern(VERB + "(?:\\s+(?:by|for|of|with|amount|successfully))?\\s*[:\\-]?\\s*" + MONEY);
    private static final Pattern BEFORE = pattern(MONEY + "\\s+(?:(?:has been|was|is|successfully)\\s+)?" + VERB);
    private static final Pattern ACTION = pattern(VERB);
    private static final Pattern SUCCESS_TO = pattern("\\bpayment\\s+(?:was\\s+)?successful\\b[\\s\\S]{0,100}?"+MONEY+"\\s+to\\s+");
    private static final Pattern AMOUNT = pattern(MONEY);
    private static final Pattern LITE = pattern("\\bupi[\\s-]*lite\\b");
    private static final Pattern FUNDING = pattern("\\b(?:top[ -]?up|load(?:ed|ing)?|add(?:ed|ing)?\\s+(?:money|funds))\\b");
    private static final Pattern RECEIPT = pattern("\\b(?:paid|sent)\\s+to\\s+([^\\r\\n₹]{1,65}?)\\s+" + MONEY);
    private static final Pattern MERCHANT = pattern("\\b(?:to|at)\\s+(?!your\\b|account\\b|a/c\\b)([\\p{L}\\d][\\p{L}\\d .@_&'-]{0,65}?)(?=\\s+(?:on|via|from|using|ref|upi ref|txn|avl|bal|a/c|at \\d)\\b|[;,!\\n]|\\.\\s|$)");
    private static final Pattern REF = pattern("\\b(?:UPI\\s*(?:ref(?:erence)?|txn)|ref(?:erence)?|UTR|RRN)(?:\\s*(?:no\\.?|number|id))?\\s*[:#.-]?\\s*(\\d{10,18})\\b");

    final long paise;
    final String merchant, method, reference;
    PaymentParser(long paise, String merchant, String method, String reference) {
        this.paise = paise; this.merchant = merchant; this.method = method; this.reference = reference;
    }
    static long paise(String number) {
        return new BigDecimal(number.replace(",", "")).movePointRight(2).longValueExact();
    }
    static PaymentParser parse(String text, String defaultMethod) {
        text=text.replace('\u00a0',' ').replace('\u202f',' ');
        boolean lite=LITE.matcher(text).find();
        if (SKIP.matcher(text).find() || (lite && FUNDING.matcher(text).find()) || (!ACTION.matcher(text).find() && !SUCCESS_TO.matcher(text).find())) return null;
        Matcher receipt=RECEIPT.matcher(text);
        boolean hasReceipt=receipt.find();
        if(hasReceipt && receipt.group(1).toLowerCase(Locale.ROOT).matches(".*\\b(?:bal|balance)\\b.*"))return null;
        Matcher amount = AFTER.matcher(text);
        String number;
        if(hasReceipt)number=receipt.group(2);
        else {
          if (!amount.find()) {
            amount = BEFORE.matcher(text);
            if (!amount.find()) {
                amount = AMOUNT.matcher(text);
                if (!amount.find()) return null;
                Matcher candidates = AMOUNT.matcher(text);
                candidates.find();
                if (candidates.find() || text.substring(0, amount.start()).toLowerCase(Locale.ROOT).matches("(?s).*\\b(?:bal|balance)\\b.*")) return null;
            }
          }
          number=amount.group(1);
        }
        long value;
        try { value = paise(number); } catch (RuntimeException e) { return null; }
        if (value <= 0 || value > 999999999999L) return null;
        Matcher merchant = MERCHANT.matcher(text), ref = REF.matcher(text);
        String low = text.toLowerCase(Locale.ROOT);
        String method = lite ? "UPI Lite" : low.contains("wallet") ? "Wallet" : low.contains("upi") ? "UPI" : low.contains("card") ? "Card" : defaultMethod;
        String payee=hasReceipt ? receipt.group(1).trim() : merchant.find() ? merchant.group(1).trim() : "";
        return new PaymentParser(value, payee, method, ref.find() ? ref.group(1) : "");
    }
}
