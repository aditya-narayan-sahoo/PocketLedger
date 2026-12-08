package local.pocketledger;

import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

final class ExpenseCsv {
    static final String HEADER="Date,Time,Amount,Method,Purpose,Merchant,Status,Source,ID";
    static final String[] METHODS={"Cash","UPI","UPI Lite","Wallet","Card","Bank","Other"};
    static final class Entry {
        String purpose, merchant, method, id;
        long amount, date;
    }

    // Escape cells that Excel might interpret as formulas, preserving literal apostrophes on round trip.
    private static boolean needsPrefix(String s) {
        String trimmed=s.trim();
        return s.startsWith("'") || (!s.isEmpty() && "\r\n\t".indexOf(s.charAt(0))>=0)
            || (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0))>=0);
    }
    static void writeRow(Writer out,String... fields)throws IOException {
        for(int i=0;i<fields.length;i++) {
            if(i>0)out.write(',');
            String s=fields[i];
            if(needsPrefix(s))s="'"+s;
            out.write('"');out.write(s.replace("\"","\"\""));out.write('"');
        }
        out.write("\r\n");
    }
    private static String unescape(String s) {return s.startsWith("'") && needsPrefix(s.substring(1)) ? s.substring(1) : s;}

    static List<Entry> read(Reader input)throws IOException {
        PushbackReader in=new PushbackReader(new BufferedReader(input),1);
        int first=in.read();
        if(first!=-1 && first!='\ufeff')in.unread(first);
        Map<String,Integer> columns=new HashMap<>();
        List<Entry> entries=new ArrayList<>();
        int number=0;
        for(List<String> cells;(cells=record(in,number+1))!=null;) {
            number++;
            if(cells.size()==1 && cells.get(0).trim().isEmpty())continue;
            if(columns.isEmpty()){
                for(int i=0;i<cells.size();i++) {
                    String name=cells.get(i).trim().toLowerCase(Locale.ROOT);
                    if(columns.put(name,i)!=null)throw new IOException("Duplicate header: "+name);
                }
                if(!columns.containsKey("amount") || !columns.containsKey("date")) throw new IOException("Include Date and Amount column headers.");
                continue;
            }
            if(cells.size()!=columns.size())throw error(number,"column count differs from the header");
            if(entries.size()>=10000)throw new IOException("Split the file into batches of 10,000 rows or fewer.");
            Entry e=new Entry();
            String raw=get(cells,columns,"amount").trim();
            if(!raw.matches("[0-9]{1,10}(\\.[0-9]{1,2})?"))throw error(number,"use a positive INR amount such as 125.50");
            e.amount=new BigDecimal(raw).movePointRight(2).longValueExact();
            if(e.amount==0)throw error(number,"amount must be positive");
            String date=get(cells,columns,"date").trim();
            try {
                String time=get(cells,columns,"time").trim();
                if(date.length()==10 && !time.isEmpty())date=date+"T"+time;
                e.date=date.length()==10 ? LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : OffsetDateTime.parse(date).toInstant().toEpochMilli();
            } catch(DateTimeException | ArithmeticException ex){throw error(number,"use YYYY-MM-DD or an ISO timestamp with offset");}
            e.method="Other";
            String method=get(cells,columns,"method").trim();
            if(!method.isEmpty()){
                for(String m:METHODS)if(m.equalsIgnoreCase(method))e.method=m;
                if(!e.method.equalsIgnoreCase(method))throw error(number,"unknown payment method");
            }
            e.purpose=get(cells,columns,"purpose");e.merchant=get(cells,columns,"merchant");
            e.id=get(cells,columns,"id").trim();
            if(!e.id.isEmpty()){
                try { UUID uuid=UUID.fromString(e.id); if(!uuid.toString().equalsIgnoreCase(e.id))throw new IllegalArgumentException();e.id=uuid.toString(); }
                catch(IllegalArgumentException ex){throw error(number,"use a Pocket Ledger UUID or leave ID blank");}
            }
            entries.add(e);
        }
        if(columns.isEmpty())throw new IOException("Missing CSV header.");
        return entries;
    }
    private static String get(List<String> cells,Map<String,Integer> columns,String key) {
        Integer i=columns.get(key);return i==null?"":unescape(cells.get(i));
    }
    private static IOException error(int number,String msg){return new IOException("CSV row "+number+": "+msg+".");}
    private static List<String> record(PushbackReader in,int number)throws IOException {
        List<String> cells=new ArrayList<>();StringBuilder value=new StringBuilder();
        boolean quoted=false,closed=false,started=false;
        int count=0;
        for(int c;(c=in.read())!=-1;) {
            if(++count>131072)throw error(number,"row too long");
            started=true;
            if(quoted){
                if(c=='"'){quoted=false;closed=true;}else value.append((char)c);
            }else if(c==',' || c=='\r' || c=='\n'){
                cells.add(value.toString());value.setLength(0);closed=false;
                if(c!=','){
                    if(c=='\r'){int next=in.read();if(next!='\n' && next!=-1)in.unread(next);}
                    return cells;
                }
            }else if(c=='"' && (value.length()==0 || closed)){
                if(closed)value.append('"');
                quoted=true;closed=false;
            }else{
                if(closed || c=='"')throw error(number,"invalid quotation marks");
                value.append((char)c);
            }
        }
        if(quoted)throw error(number,"unterminated quoted cell");
        if(!started)return null;
        cells.add(value.toString());return cells;
    }
}
