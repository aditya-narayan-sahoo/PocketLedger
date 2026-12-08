package local.pocketledger;

public class PaymentParserCheck {
    private static int checked;
    static void accepts(String msg, long amount, String merchant, String method, String ref) {
        PaymentParser p = PaymentParser.parse(msg, "Bank");
        if (p == null || p.paise != amount || !merchant.equals(p.merchant) || !method.equals(p.method) || !ref.equals(p.reference))
            throw new AssertionError(msg);
        checked++;
    }
    static void rejects(String msg) {
        if (PaymentParser.parse(msg, "Bank") != null) throw new AssertionError(msg);
        checked++;
    }
    public static void main(String[] args) {
        accepts("A/c XX12 debited by Rs. 1,250.50 to Fresh Mart on 04-Dec. UPI Ref: 123456789012. Avl bal Rs. 6000",125050,"Fresh Mart","UPI","123456789012");
        accepts("₹89 paid to Corner Tea",8900,"Corner Tea","Bank","");
        accepts("Sent INR 300 to Asha via UPI",30000,"Asha","UPI","");
        accepts("Wallet charged ₹42.10",4210,"","Wallet","");
        accepts("Rs 499.99 spent at Metro on your card",49999,"Metro","Card","");
        rejects("Received ₹299 via UPI");
        rejects("Failed to pay. ₹400 debited will be reversed.");
        rejects("OTP for ₹200 payment");
        rejects("You sent money. Available balance ₹909");
        rejects("Collect request: pay Rs 200");
        rejects("Bill reminder: INR 999 due");
        rejects("Sent ₹0.00");
        rejects("Sent Rs 9.999");
        accepts("Payment successful\n₹12.50 to Tea Stall",1250,"Tea Stall","Bank","");
        rejects("Payment successful\nReceived ₹12.50 from Tea Stall");
        rejects("Payment successful: ₹40");
        accepts("Paid to\nCorner Tea\n₹35\nUPI Lite balance ₹190",3500,"Corner Tea","UPI Lite","");
        accepts("₹17 paid to Asha via UPI LITE",1700,"Asha","UPI Lite","");
        rejects("UPI Lite top-up: Rs 500 debited");
        rejects("Received ₹120 via UPI Lite");
        rejects("UPI Lite balance ₹180");
        System.out.println(checked + " parser checks passed");
    }
}
