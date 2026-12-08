package local.pocketledger;

import java.io.*;
import java.time.Instant;
import java.util.List;

public final class ExpenseCsvCheck {
    static List<ExpenseCsv.Entry> parse(String s)throws Exception {return ExpenseCsv.read(new StringReader(s));}
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void reject(String s)throws Exception {
        try{parse(s);throw new AssertionError("Unexpected success");}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception {
        StringWriter out=new StringWriter();out.write("\ufeff"+ExpenseCsv.HEADER+"\r\n");
        String purpose="=1+1\nTea, \"two\"";String merchant="'@market";
        ExpenseCsv.writeRow(out,"2026-12-08","09:10:11.123+05:30","49.90","UPI",purpose,merchant,"Confirmed","Manual","21df989a-f535-4654-9318-c2c09abba11f");
        ExpenseCsv.Entry e=parse(out.toString()).get(0);
        check(out.toString().contains("\"'=1+1"));
        check(e.amount==4990 && e.method.equals("UPI") && e.purpose.equals(purpose) && e.merchant.equals(merchant));
        check(e.date==Instant.parse("2026-12-08T03:40:11.123Z").toEpochMilli());
        e=parse("amount,date\n1.05,2026-02-28").get(0);check(e.amount==105 && e.method.equals("Other") && e.id.isEmpty());
        check(parse("Date,Amount\r\n").isEmpty());
        reject("date,amount\n2026-02-29,24");
        reject("date,amount\n2026-01-01,0");
        reject("date,amount\n2026-01-01,1.234");
        reject("date,amount\n2026-01-01,1,00");
        reject("date,amount\n\"not finished");
        reject("date,amount,method\n2026-01-01,24,Cryptocurrency");
        reject("date,amount,id\n2026-01-01,24,bad");
        reject("date,purpose\n2026-01-01,Tea");
        System.out.println("CSV round-trip and validation checks passed");
    }
}
