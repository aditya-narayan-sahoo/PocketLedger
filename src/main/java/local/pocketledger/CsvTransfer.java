package local.pocketledger;

import android.content.Context;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

final class CsvTransfer {
    static int exportFile(Context c,Uri uri)throws Exception {
        JSONArray rows=Vault.read(c).getJSONArray("rows");
        OutputStream stream=c.getContentResolver().openOutputStream(uri,"wt");
        if(stream==null)throw new IOException("Could not open the destination.");
        try(Writer out=new BufferedWriter(new OutputStreamWriter(stream,StandardCharsets.UTF_8))) {
            out.write('\ufeff');out.write(ExpenseCsv.HEADER);out.write("\r\n");
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                OffsetDateTime date=Instant.ofEpochMilli(row.getLong("date")).atZone(ZoneId.systemDefault()).toOffsetDateTime();
                ExpenseCsv.writeRow(out,date.toLocalDate().toString(),date.toOffsetTime().toString(),
                    BigDecimal.valueOf(row.getLong("amount"),2).toPlainString(),row.getString("method"),row.getString("purpose"),
                    row.getString("merchant"),row.getBoolean("pending")?"Review":"Confirmed",row.getString("source"),row.getString("id"));
            }
        }
        return rows.length();
    }
    static String importFile(Context c,Uri uri)throws Exception {
        byte[] file;
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Could not open the file.");
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            byte[] block=new byte[8192];
            for(int n;(n=in.read(block))!=-1;){
                if(buf.size()+n>8*1024*1024)throw new IOException("Split the CSV into files under 8 MB.");
                buf.write(block,0,n);
            }
            file=buf.toByteArray();
        }
        String hash=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(file),android.util.Base64.NO_WRAP);
        String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
        List<ExpenseCsv.Entry> entries=ExpenseCsv.read(new StringReader(text));
        int[] added={0};
        Vault.change(c,state->{
            JSONArray rows=state.getJSONArray("rows");Set<String> ids=new HashSet<>();
            for(int i=0;i<rows.length();i++)ids.add(rows.getJSONObject(i).getString("id"));
            int index=0;
            for(ExpenseCsv.Entry e:entries){
                String id=e.id.isEmpty()?UUID.nameUUIDFromBytes((hash+"|"+index).getBytes(StandardCharsets.UTF_8)).toString():e.id;
                index++;
                if(!ids.add(id))continue;
                rows.put(Vault.row(e.amount,e.method,e.purpose,e.merchant,e.date,"CSV import",true).put("id",id));
                added[0]++;
            }
        });
        return added[0]+" added to Review · "+(entries.size()-added[0])+" already present";
    }
}
