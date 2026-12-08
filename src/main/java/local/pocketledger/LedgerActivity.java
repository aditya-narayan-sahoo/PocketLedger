package local.pocketledger;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.math.BigDecimal;
import java.text.*;
import java.util.*;

public final class LedgerActivity extends Activity {
    private int ink,accent,muted,paper,surface,secondary,onAccent;
    private static final String[] THEMES = {"Light","Dark","Pitch Black"};
    private int themeChoice;
    private String requestedDraft;
    private static final String[] METHODS = ExpenseCsv.METHODS;
    private int visibleRows=60;
    private static final int EXPORT=10, IMPORT=11;
    private static final Locale INDIA = new Locale("en","IN");
    private LinearLayout root, content;
    private String tab = "Ledger", query = "";
    private String settingsReturn="Ledger";
    private ScrollView scroll;
    private boolean editing;
    private final BroadcastReceiver changed = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { if (!editing) draw(); }
    };

    @Override public void onCreate(Bundle state) {
        themeChoice = getPreferences(MODE_PRIVATE).getInt("theme",0);
        boolean dark=themeChoice!=0;
        if(dark)setTheme(android.R.style.Theme_Material_NoActionBar);
        Appearance.apply(this,dark);
        accent=Appearance.swatch(this,Appearance.selected(this),dark);
        // The older platform accent can be too light for small text on a light surface.
        if(!dark && Color.luminance(accent)>0.17)accent=Appearance.mix(accent,Color.BLACK,0.32f);
        onAccent=Appearance.foreground(accent);
        ink=dark?0xfff2f1f4:0xff1d1b20;muted=dark?0xffc5c2ca:0xff55525b;
        paper=themeChoice==2?Color.BLACK:Appearance.mix(dark?0xff151419:Color.WHITE,accent,dark?0.035f:0.055f);
        surface=themeChoice==2?0xff111111:dark?Appearance.mix(0xff211f24,accent,0.03f):Color.WHITE;
        secondary=Appearance.mix(surface,accent,dark?0.16f:0.12f);
        super.onCreate(state);
        ReviewNotifications.createChannel(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(paper);
        getWindow().setNavigationBarColor(paper);
        getWindow().getDecorView().setSystemUiVisibility(themeChoice == 0 ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        root = column();
        root.setBackgroundColor(paper);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 35) {
                android.graphics.Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }
            return in;
        });
        setContentView(root);
        if (state != null) {tab = state.getString("tab","Ledger");settingsReturn=state.getString("settingsReturn","Ledger");}
        if (state == null) receiveReview(getIntent());
        else requestedDraft = state.getString("requestedDraft");
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); out.putString("tab",tab); out.putString("requestedDraft",requestedDraft);
        out.putString("settingsReturn",settingsReturn);
    }
    private void receiveReview(Intent i) {
        if("local.pocketledger.SHOW_REVIEW".equals(i.getAction()))tab="Review";
        if (ReviewNotifications.OPEN.equals(i.getAction()) && i.getData()!=null) {
            requestedDraft=i.getData().getLastPathSegment();
            tab="Review";
        }
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        receiveReview(intent);
        if (!editing) draw();
        else if (requestedDraft!=null) toast("Finish this edit to open the selected payment.");
    }
    @Override public void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter("local.pocketledger.CHANGED");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(changed,f,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(changed,f);
    }
    @Override public void onStop() { unregisterReceiver(changed); super.onStop(); }
    @Override public void onResume() {
        super.onResume();
        if (!editing) draw();
        if (!editing && ReviewNotifications.needsPermission(this) && !getPreferences(MODE_PRIVATE).getBoolean("askedForAlerts",false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("askedForAlerts",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},3);
        }
    }
    private int dp(int n) { return Math.round(getResources().getDisplayMetrics().density*n); }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    private void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    private GradientDrawable bg(int color,int radius) {
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    private TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }
    private void space(LinearLayout l,int height) { l.addView(new View(this),1,dp(height)); }
    private LinearLayout section(String title){
        LinearLayout panel=column();panel.setBackground(bg(surface,20));pad(panel,18,16);
        content.addView(panel);space(content,12);
        panel.addView(label(title,19,ink,true));space(panel,6);return panel;
    }
    private Button button(String s,boolean primary,Runnable click) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(15); b.setTextColor(primary?onAccent:accent);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22888888),bg(primary?accent:secondary,16),null)); b.setStateListAnimator(null); b.setMinHeight(dp(48)); pad(b,12,6);
        b.setOnClickListener(v->click.run()); return b;
    }
    private void openSettings(){settingsReturn=tab;tab="Settings";draw();}
    @Override public void onBackPressed(){
        if(tab.equals("Settings")){tab=settingsReturn;draw();}
        else if(!tab.equals("Ledger")){tab="Ledger";draw();}
        else super.onBackPressed();
    }
    private ImageView icon(int resource,int color){
        ImageView v=new ImageView(this);v.setImageResource(resource);v.setColorFilter(color);return v;
    }
    private void nav(LinearLayout bar,String name,String title,int resource) {
        boolean active=tab.equals(name);
        LinearLayout item=column();item.setGravity(Gravity.CENTER);pad(item,2,4);
        ImageView glyph=icon(resource,active?accent:muted);pad(glyph,12,3);
        if(active)glyph.setBackground(bg(secondary,14));
        item.addView(glyph,dp(52),dp(28));
        TextView caption=label(title,12,active?accent:muted,active);
        caption.setGravity(Gravity.CENTER);caption.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        item.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        item.setContentDescription(title);item.setFocusable(true);item.setSelected(active);
        item.setOnClickListener(v->{tab=name;visibleRows=60;draw();});
        bar.addView(item,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void toolbar(){
        LinearLayout row=new LinearLayout(this);pad(row,18,3);row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark=icon(R.drawable.nav_ledger,onAccent);pad(mark,6,6);mark.setBackground(bg(accent,9));row.addView(mark,dp(32),dp(32));
        TextView name=label("Pocket Ledger",18,ink,true);pad(name,9,0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        boolean settings=tab.equals("Settings");ImageView action=icon(settings?R.drawable.nav_back:R.drawable.nav_settings,ink);
        pad(action,12,12);action.setBackground(bg(surface,20));action.setContentDescription(settings?"Back":"Settings");action.setFocusable(true);
        action.setOnClickListener(v->{if(settings)onBackPressed();else openSettings();});row.addView(action,dp(48),dp(48));
        root.addView(row);
    }
    private void draw() {
        JSONObject state;
        try { state=Vault.read(this); } catch(Exception e) {
            root.removeAllViews(); root.addView(label("Your encrypted ledger could not be opened.",20,ink,true)); return;
        }
        root.removeAllViews();
        toolbar();
        scroll=new ScrollView(this); content=column(); pad(content,20,20); scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        JSONArray rows=state.optJSONArray("rows");
        ArrayList<JSONObject> all=new ArrayList<>();
        int pending=0;
        for(int i=0;i<rows.length();i++){ JSONObject r=rows.optJSONObject(i); all.add(r); if(r.optBoolean("pending"))pending++; }
        all.sort((a,b)->Long.compare(b.optLong("date"),a.optLong("date")));
        TextView heading=label(tab.equals("Ledger")?"Overview":tab.equals("Review")?"Review inbox":tab,34,ink,true);
        heading.setLetterSpacing(-0.035f);content.addView(heading); space(content,18);
        if(tab.equals("Settings")) settings();
        else if(tab.equals("Capture")) capturePanel();
        else if(tab.equals("Ledger")) ledger(all);
        else {
            content.addView(label(pending==0?"You’re all caught up.":"Check each payment and add what it was for.",16,muted,false));
            space(content,14);
            int count=0;
            for(JSONObject r:all) if(r.optBoolean("pending") && ++count<=visibleRows) card(r);
            if(count>visibleRows) more();
        }
        if(!tab.equals("Settings")){
            LinearLayout bar=new LinearLayout(this);pad(bar,8,4);bar.setBackgroundColor(surface);root.addView(bar);
            nav(bar,"Ledger","Ledger",R.drawable.nav_ledger);
            nav(bar,"Review",pending==0?"Review":"Review · "+pending,R.drawable.nav_review);
            nav(bar,"Capture","Capture",R.drawable.nav_capture);
        }
        if (requestedDraft != null && !editing) {
            String id=requestedDraft;
            requestedDraft=null;
            for(JSONObject row:all) {
                if(id.equals(row.optString("id")) && row.optBoolean("pending")) { form(row); return; }
            }
            toast("This payment has already been reviewed.");
        }
    }
    private String money(long amount) {
        NumberFormat n=NumberFormat.getCurrencyInstance(INDIA); n.setCurrency(Currency.getInstance("INR"));
        if(amount%100==0)n.setMaximumFractionDigits(0);
        return n.format(BigDecimal.valueOf(amount,2));
    }
    private void more(){
        content.addView(button("Show more",false,()->{
            int y=scroll.getScrollY();visibleRows+=60;draw();scroll.post(()->scroll.scrollTo(0,y));
        }));
    }
    private String date(long t,String pattern) {return new SimpleDateFormat(pattern,INDIA).format(new Date(t));}
    private void ledger(List<JSONObject> all) {
        long now=System.currentTimeMillis(), total=0; String month=date(now,"yyyyMM");
        int transactions=0;Map<String,Long> methods=new HashMap<>();
        for(JSONObject r:all) if(!r.optBoolean("pending") && month.equals(date(r.optLong("date"),"yyyyMM"))){
            long value=r.optLong("amount");total+=value;transactions++;methods.merge(r.optString("method"),value,Long::sum);
        }
        LinearLayout hero=column();int deep=Appearance.mix(accent,Color.BLACK,0.62f);
        GradientDrawable wash=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{deep,Appearance.mix(accent,Color.BLACK,0.45f)});
        wash.setCornerRadius(dp(28));hero.setBackground(wash);pad(hero,24,22);content.addView(hero);
        hero.addView(label(date(now,"MMMM yyyy")+"  ·  Total spent",15,Color.WHITE,false));space(hero,8);
        TextView sum=label(money(total),42,Color.WHITE,true);sum.setLetterSpacing(-0.045f);hero.addView(sum);
        hero.addView(label(transactions+" confirmed "+(transactions==1?"expense":"expenses"),14,Color.WHITE,false));space(hero,18);
        Button add=button("+   Add expense",false,()->form(null));add.setBackground(bg(Color.WHITE,24));add.setTextColor(deep);hero.addView(add,new LinearLayout.LayoutParams(-2,-2));space(content,14);
        if(!methods.isEmpty()){
            LinearLayout panel=section("Spending by payment method");
            List<Map.Entry<String,Long>> ordered=new ArrayList<>(methods.entrySet());
            ordered.sort(Map.Entry.<String,Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
            for(Map.Entry<String,Long> entry:ordered){
                LinearLayout row=new LinearLayout(this);space(panel,8);panel.addView(row);
                row.addView(label(entry.getKey(),14,ink,false),new LinearLayout.LayoutParams(0,-2,1));
                row.addView(label(money(entry.getValue()),14,ink,true));space(panel,4);
                LinearLayout track=new LinearLayout(this);track.setBackground(bg(secondary,3));track.setWeightSum(1f);panel.addView(track,-1,dp(5));
                View fill=new View(this);fill.setBackground(bg(accent,3));track.addView(fill,new LinearLayout.LayoutParams(0,-1,(float)((double)entry.getValue()/total)));
            }
        }
        LinearLayout line=new LinearLayout(this); line.setGravity(Gravity.CENTER_VERTICAL); content.addView(line);
        line.addView(label("History",22,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        line.addView(button(query.isEmpty()?"Search":"Clear search",false,()->{
            if(!query.isEmpty()){query="";draw();return;}
            EditText field=input("Purpose, merchant or method","");
            new AlertDialog.Builder(this).setTitle("Search expenses").setView(field).setNegativeButton("Cancel",null)
                .setPositiveButton("Search",(d,w)->{query=field.getText().toString().trim().toLowerCase(INDIA);draw();}).show();
        })); space(content,12);
        String last=""; int count=0;
        for(JSONObject r:all){
            if(r.optBoolean("pending"))continue;
            if(!(r.optString("purpose")+" "+r.optString("merchant")+" "+r.optString("method")).toLowerCase(INDIA).contains(query))continue;
            if(++count>visibleRows)continue;
            String day=date(r.optLong("date"),"EEE, d MMM yyyy");
            if(!last.equals(day)){space(content,6);content.addView(label(day,14,muted,true));space(content,6);last=day;}
            card(r);
        }
        if(count>visibleRows)more();
        if(count==0)content.addView(label(query.isEmpty()?"Your confirmed expenses will appear here.":"No matching expenses.",16,muted,false));
    }
    private void card(JSONObject r) {
        boolean pending=r.optBoolean("pending");
        LinearLayout box=column(); box.setBackground(bg(surface,14)); pad(box,15,13);content.addView(box);space(content,7);
        LinearLayout line=new LinearLayout(this);box.addView(line);
        String merchant=r.optString("merchant");
        line.addView(label(pending?(merchant.isEmpty()?"Payment":merchant):r.optString("purpose"),18,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        line.addView(label(money(r.optLong("amount")),18,accent,true));
        space(box,5); box.addView(label(r.optString("method")+"  ·  "+(pending?r.optString("source")+"  ·  "+date(r.optLong("date"),"d MMM, h:mm a"):merchant.isEmpty()?r.optString("source"):merchant),14,muted,false));
        if(pending && !r.optString("purpose").isEmpty())box.addView(label(r.optString("purpose"),15,ink,false));
        if(pending){space(box,5);box.addView(label("Review payment  ›",14,accent,true));}
        box.setOnClickListener(v->form(r)); box.setFocusable(true);
    }
    private EditText input(String hint,String value) {
        EditText e=new EditText(this); e.setSingleLine();e.setTextSize(17);e.setHint(hint);e.setText(value);return e;
    }
    private void field(LinearLayout l,String name,View view) {space(l,10);l.addView(label(name,14,muted,true));l.addView(view);}
    private void form(JSONObject existing) {
        boolean pending=existing!=null && existing.optBoolean("pending");
        LinearLayout f=column();pad(f,20,6);ScrollView wrap=new ScrollView(this);wrap.addView(f);
        EditText amount=input("0.00",existing==null?"":BigDecimal.valueOf(existing.optLong("amount"),2).toPlainString());
        amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);field(f,"Amount (₹)",amount);
        EditText purpose=input("e.g. Lunch at work",existing==null?"":existing.optString("purpose"));field(f,"Purpose",purpose);
        EditText merchant=input("Optional",existing==null?"":existing.optString("merchant"));field(f,"Paid to",merchant);
        Spinner method=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,METHODS);
        method.setAdapter(adapter); if(existing!=null)method.setSelection(Math.max(0,Arrays.asList(METHODS).indexOf(existing.optString("method"))));
        field(f,"Payment method",method);
        Calendar cal=Calendar.getInstance();if(existing!=null)cal.setTimeInMillis(existing.optLong("date"));
        Button day=button(date(cal.getTimeInMillis(),"d MMM yyyy"),false,()->{});
        day.setOnClickListener(v->new DatePickerDialog(this,(view,y,m,d)->{cal.set(y,m,d);day.setText(date(cal.getTimeInMillis(),"d MMM yyyy"));},
            cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show());field(f,"Expense date",day);
        if(existing!=null){space(f,10);f.addView(label("Source · "+existing.optString("source"),14,muted,false));}
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(pending?"Review payment":existing==null?"Add expense":"Edit expense").setView(wrap)
            .setNegativeButton("Cancel",null).setPositiveButton(pending?"Confirm":"Save",null);
        if(existing!=null)builder.setNeutralButton(pending?"Dismiss":"Delete",null);
        AlertDialog dialog=builder.create();editing=true;dialog.setOnDismissListener(d->{editing=false;draw();});dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            String raw=amount.getText().toString().trim();long value;
            try {if(!raw.matches("[0-9]{1,10}(\\.[0-9]{1,2})?"))throw new NumberFormatException();value=PaymentParser.paise(raw);if(value<=0)throw new NumberFormatException();}
            catch(RuntimeException e){amount.setError("Enter a positive amount with up to two decimals");return;}
            String why=purpose.getText().toString().trim();if(why.isEmpty()){purpose.setError("Enter what this expense was for");return;}
            try{
                JSONObject entry=Vault.row(value,method.getSelectedItem().toString(),why,merchant.getText().toString().trim(),cal.getTimeInMillis(),existing==null?"Manual":existing.optString("source"),false);
                if(existing!=null)entry.put("id",existing.getString("id"));
                replace(existing,entry);dialog.dismiss();
            }catch(Exception e){toast("Could not save this expense");}
        });
        if(existing!=null)dialog.getButton(-3).setOnClickListener(v->new AlertDialog.Builder(this)
            .setTitle(pending?"Dismiss this draft?":"Delete this expense?").setNegativeButton("Keep",null)
            .setPositiveButton(pending?"Dismiss":"Delete",(a,b)->{try{replace(existing,null);dialog.dismiss();}catch(Exception e){toast("Could not remove this entry");}}).show());
    }
    private void replace(JSONObject old,JSONObject entry)throws Exception {
        Vault.change(this,state->{
            JSONArray rows=state.getJSONArray("rows");
            if(old!=null){
                int i=0;while(i<rows.length()&&!rows.getJSONObject(i).getString("id").equals(old.getString("id")))i++;
                if(i==rows.length())throw new IllegalStateException();
                rows.remove(i);
            }
            if(entry!=null)rows.put(entry);
        });
        if(old!=null && old.optBoolean("pending")) ReviewNotifications.clear(this,old.getString("id"));
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    private boolean listenerEnabled(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        ComponentName listener=new ComponentName(this,PaymentAlerts.class);
        String listeners=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        return Build.VERSION.SDK_INT>=27 ? nm.isNotificationListenerAccessGranted(listener)
            : listeners!=null && Arrays.asList(listeners.split(":")).contains(listener.flattenToString());
    }
    private void capturePanel(){
        LinearLayout panel=section("UPI app notifications");
        panel.addView(label((listenerEnabled()?"Access enabled. ":"Access is off. ")+"A supported UPI app’s outgoing payment alert can create a draft at any amount, even when your bank skips the SMS. Enable transaction notifications in your payment app too.",16,muted,false));
        space(panel,12);panel.addView(button("Capture settings",false,this::openSettings));
        panel=section("Missing a payment?");
        panel.addView(label("For a silent PhonePe UPI Lite payment, share the receipt to Pocket Ledger or choose its image here. Check the details before adding it to Review.",16,muted,false));
        space(panel,12);panel.addView(button("Choose receipt image",true,()->startActivity(new Intent(this,ReceiptActivity.class))));
        space(panel,8);panel.addView(button("Paste receipt",false,()->{
            EditText receipt=input("e.g. Paid ₹45 to Corner Tea","");receipt.setSingleLine(false);receipt.setMinLines(3);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Paste payment receipt").setView(receipt)
                .setPositiveButton("Create draft",null).setNegativeButton("Cancel",null).create();
            dialog.show();dialog.getButton(-1).setOnClickListener(v->{
                String body=receipt.getText().toString().trim();
                String error=Vault.capture(this,body,"UPI","Pasted receipt",body,System.currentTimeMillis());
                if(error!=null){receipt.setError(error);return;}
                dialog.dismiss();tab="Review";draw();
            });
        }));space(panel,8);panel.addView(button("Enter expense manually",false,()->form(null)));
    }
    private void settings(){
        LinearLayout panel=section("Appearance");
        panel.addView(button("Theme · "+THEMES[themeChoice],false,()->new AlertDialog.Builder(this)
            .setTitle("Choose a theme").setSingleChoiceItems(THEMES,themeChoice,(dialog,choice)->{
                dialog.dismiss();
                if(choice!=themeChoice) {
                    getPreferences(MODE_PRIVATE).edit().putInt("theme",choice).apply();
                    recreate();
                }
            }).setNegativeButton("Cancel",null).show()));
        space(panel,16);panel.addView(label("Accent color",16,ink,true));space(panel,4);
        int selected=Appearance.selected(this);
        for(int start=0;start<Appearance.NAMES.length;start+=2){
            LinearLayout row=new LinearLayout(this);panel.addView(row);
            for(int i=start;i<start+2;i++){
                final int choice=i;boolean active=selected==i;
                int color=Appearance.swatch(this,i,themeChoice!=0);
                Button tile=button(Appearance.NAMES[i],false,()->{
                    if(choice!=selected){getPreferences(MODE_PRIVATE).edit().putInt("accent",choice).apply();recreate();}
                });
                GradientDrawable outline=bg(active?secondary:surface,14);outline.setStroke(dp(active?2:1),active?accent:Appearance.mix(surface,ink,0.22f));
                tile.setBackground(outline);tile.setTextColor(ink);tile.setTextSize(14);pad(tile,8,4);
                GradientDrawable swatch=bg(color,12);swatch.setBounds(0,0,dp(18),dp(18));
                tile.setCompoundDrawablesRelative(swatch,null,null,null);tile.setCompoundDrawablePadding(dp(4));
                tile.setSelected(active);tile.setContentDescription(Appearance.NAMES[i]+(active?", selected":""));
                LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1);size.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(tile,size);
            }
        }
        panel=section("Review alerts");
        boolean alerts=ReviewNotifications.enabled(this);
        panel.addView(label(alerts?"Enabled · Tap a payment alert to edit and confirm it.":"Off · Enable alerts to review each new payment as it arrives.",15,muted,false));space(panel,8);
        panel.addView(button(alerts?"Manage review alerts":"Enable review alerts",false,()->{
            if(ReviewNotifications.needsPermission(this) && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},3);
            else startActivity(ReviewNotifications.settings(this));
        }));

        boolean sms=checkSelfPermission(Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED;
        panel=section("Incoming SMS");
        panel.addView(label(sms?"SMS access is enabled.":"Allow SMS access to detect new bank debit alerts.",15,muted,false));space(panel,8);
        panel.addView(button(sms?"Manage SMS permission":"Allow SMS access",false,()->{
            if(sms)appSettings();else requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS},2);
        }));
        panel=section("Payment notifications");
        boolean enabled=listenerEnabled();
        panel.addView(label((enabled?"Enabled":"Disabled")+" · "+android.text.TextUtils.join(", ",PaymentAlerts.APPS.values()),15,muted,false));
        space(panel,8);panel.addView(button("Manage notification access",false,()->{
            try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(ActivityNotFoundException e){appSettings();}
        }));
        panel=section("Excel & CSV");
        panel.addView(label("Export confirmed expenses and drafts as an unencrypted CSV. Save it somewhere private. Imports require Date and Amount columns and go to Review.",15,muted,false));
        space(panel,8);panel.addView(button("Export CSV",false,()->pickCsv(EXPORT)));
        space(panel,8);panel.addView(button("Import CSV for review",false,()->pickCsv(IMPORT)));
        panel=section("Device storage");
        panel.addView(label("Expenses and drafts are encrypted on this phone. Uninstalling Pocket Ledger or clearing its storage erases your ledger.",15,muted,false));
    }
    private void pickCsv(int action){
        Intent i=new Intent(action==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE).setType(action==EXPORT?"text/csv":"*/*");
        if(action==EXPORT)i.putExtra(Intent.EXTRA_TITLE,"PocketLedger-"+date(System.currentTimeMillis(),"yyyy-MM-dd")+".csv");
        try{startActivityForResult(i,action);}catch(ActivityNotFoundException e){toast("No document picker available.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if((request!=IMPORT && request!=EXPORT)||result!=RESULT_OK||data==null||data.getData()==null)return;
        android.net.Uri uri=data.getData();
        Context app=getApplicationContext();
        new Thread(()->{
            String resultText;
            boolean success=false;
            try{
                resultText=request==IMPORT?CsvTransfer.importFile(app,uri):CsvTransfer.exportFile(app,uri)+" rows exported";
                success=true;
            }catch(Exception e){
                resultText=e instanceof java.io.IOException && e.getMessage()!=null?e.getMessage():"Could not complete the file transfer.";
            }
            final String message=resultText;final boolean imported=success && request==IMPORT;
            runOnUiThread(()->{
                if(imported)app.sendBroadcast(new Intent("local.pocketledger.CHANGED").setPackage(getPackageName()));
                Toast.makeText(app,message,Toast.LENGTH_LONG).show();
                if(imported && !isFinishing() && !isDestroyed() && !editing){tab="Review";visibleRows=60;draw();}
            });
        },"Ledger CSV").start();
    }
    private void appSettings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
    @Override public void onRequestPermissionsResult(int request,String[] perms,int[] results){
        super.onRequestPermissionsResult(request,perms,results);draw();
        if(request==2 && (results.length==0 || results[0]!=PackageManager.PERMISSION_GRANTED)){
            new AlertDialog.Builder(this).setTitle("SMS access is off").setMessage("You can enable SMS in app permissions if your phone allows it. Payment notifications and manual entry work independently.")
            .setNegativeButton("Close",null).setPositiveButton("App settings",(d,w)->appSettings()).show();
        }
    }
}
