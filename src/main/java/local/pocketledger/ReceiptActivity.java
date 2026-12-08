package local.pocketledger;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.*;
import java.math.BigDecimal;
import java.util.Calendar;

// A receipt is only added to Review after the user checks the extracted details.
public final class ReceiptActivity extends Activity {
    private LinearLayout page;
    private EditText amount, payee;
    private Spinner method;
    private Button save,day;
    private TextView status;
    private ImageView preview;
    private String reference="", identity="";
    private final Calendar date=Calendar.getInstance();

    @Override public void onCreate(Bundle state){
        int theme=getSharedPreferences("LedgerActivity",MODE_PRIVATE).getInt("theme",0);
        setTheme(theme==0?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        Appearance.apply(this,theme!=0);
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);page=new LinearLayout(this);page.setOrientation(1);
        if(theme==2)scroll.setBackgroundColor(Color.BLACK);
        int pad=dp(20);page.setPadding(pad,pad,pad,pad);scroll.addView(page);setContentView(scroll);
        if(android.os.Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return i;
        });
        TextView title=label("Import receipt",30);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        status=label("Check the payment details before adding the draft.",16);
        preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setContentDescription("Shared payment receipt");
        preview.setVisibility(View.GONE);page.addView(preview,-1,dp(220));
        label("Amount (₹)",14);amount=new EditText(this);amount.setSingleLine();amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);page.addView(amount);
        label("Paid to",14);payee=new EditText(this);payee.setSingleLine();page.addView(payee);
        label("Payment method",14);method=new Spinner(this);
        method.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,ExpenseCsv.METHODS));method.setSelection(1);page.addView(method);
        day=button("",()->new DatePickerDialog(this,(v,y,m,d)->{date.set(y,m,d);updateDay();},date.get(Calendar.YEAR),date.get(Calendar.MONTH),date.get(Calendar.DAY_OF_MONTH)).show());updateDay();
        save=button("Add to Review",this::save);
        int accent=Appearance.swatch(this,Appearance.selected(this),theme!=0);
        save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));
        save.setTextColor(Appearance.foreground(accent));button("Cancel",this::finish);
        Intent i=getIntent();
        if(Intent.ACTION_SEND.equals(i.getAction()) && "text/plain".equals(i.getType())){
            CharSequence raw=i.getCharSequenceExtra(Intent.EXTRA_TEXT);
            fill(raw==null?"":raw.toString());
        }else if(Intent.ACTION_SEND.equals(i.getAction()) && i.getType()!=null && i.getType().startsWith("image/")){
            Uri uri=i.getParcelableExtra(Intent.EXTRA_STREAM);
            if(uri==null && i.getClipData()!=null && i.getClipData().getItemCount()>0)uri=i.getClipData().getItemAt(0).getUri();
            readImage(uri);
        }else if(state==null){
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),1);
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1)return;
        if(result!=RESULT_OK || data==null){finish();return;}
        readImage(data.getData());
    }
    private int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    private TextView label(String text,int size){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setPadding(0,dp(10),0,dp(4));page.addView(v);return v;
    }
    private Button button(String text,Runnable click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setOnClickListener(v->click.run());page.addView(b);return b;
    }
    private void updateDay(){day.setText(android.text.format.DateFormat.getLongDateFormat(this).format(date.getTime()));}
    private void busy(boolean busy){amount.setEnabled(!busy);payee.setEnabled(!busy);method.setEnabled(!busy);save.setEnabled(!busy);}
    private void fill(String text){
        if(isDestroyed()||isFinishing())return;
        text=text.length()>24000?text.substring(0,24000):text;
        identity=text;
        PaymentParser p=PaymentParser.parse(text,"UPI");
        if(p!=null){
            amount.setText(BigDecimal.valueOf(p.paise,2).toPlainString());payee.setText(p.merchant);reference=p.reference;
            method.setSelection(java.util.Arrays.asList(ExpenseCsv.METHODS).indexOf(p.method));
            status.setText("Check the amount, recipient and date.");
        }else{
            if(text.toLowerCase(java.util.Locale.ROOT).matches("(?s).*\\bupi[\\s-]*lite\\b.*"))
                method.setSelection(java.util.Arrays.asList(ExpenseCsv.METHODS).indexOf("UPI Lite"));
            status.setText("Enter the outgoing payment amount and check the date against your receipt.");
        }
        busy(false);
    }
    private void readImage(Uri uri){
        if(uri==null || !"content".equals(uri.getScheme())){fill("");return;}
        busy(true);status.setText("Reading receipt on this phone…");
        new Thread(()->{
            try{
                BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}
                if(opt.outWidth<=0 || opt.outHeight<=0)throw new IOException();
                opt.inSampleSize=1;
                while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>2400)opt.inSampleSize*=2;
                opt.inJustDecodeBounds=false;
                Bitmap bitmap;
                try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,opt);}
                if(bitmap==null)throw new IOException();
                int orientation=1;
                try(InputStream in=getContentResolver().openInputStream(uri)){orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}
                catch(IOException ignored){}
                int rotation=orientation==6?90:orientation==3?180:orientation==8?270:0;
                Matrix matrix=new Matrix();matrix.postRotate(rotation);
                Bitmap aligned=rotation==0?bitmap:Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
                runOnUiThread(()->recognize(aligned));
            }catch(Exception e){runOnUiThread(()->fill(""));}
        },"Read receipt").start();
    }
    private void recognize(Bitmap bitmap){
        if(isDestroyed()||isFinishing())return;
        preview.setImageBitmap(bitmap);preview.setVisibility(View.VISIBLE);
        TextRecognizer reader=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        reader.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(result->fill(result.getText()))
            .addOnFailureListener(e->fill("")).addOnCompleteListener(task->reader.close());
    }
    private void save(){
        String raw=amount.getText().toString().trim();
        if(!raw.matches("[0-9]{1,10}(\\.[0-9]{1,2})?") || PaymentParser.paise(raw)<=0){amount.setError("Enter a positive amount");return;}
        PaymentParser p=new PaymentParser(PaymentParser.paise(raw),payee.getText().toString().trim(),method.getSelectedItem().toString(),reference);
        String error=Vault.saveCapture(this,p,"Shared receipt",identity.isEmpty()?String.valueOf(date.getTimeInMillis()):identity,date.getTimeInMillis());
        if(error!=null){status.setText(error);return;}
        startActivity(new Intent(this,LedgerActivity.class).setAction("local.pocketledger.SHOW_REVIEW")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();
    }
}
