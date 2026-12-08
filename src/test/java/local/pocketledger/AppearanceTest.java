package local.pocketledger;

import android.view.*;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=32)
public class AppearanceTest {
    @Test public void captionsAndIconsShareTheSameCenterAtPhoneWidths(){
        LedgerActivity a=Robolectric.buildActivity(LedgerActivity.class).setup().get();
        LinearLayout root=(LinearLayout)((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
        LinearLayout nav=(LinearLayout)root.getChildAt(root.getChildCount()-1);
        assertEquals(3,nav.getChildCount());
        for(int width:new int[]{320,412}){
            nav.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            nav.layout(0,0,width,nav.getMeasuredHeight());
            for(int i=0;i<nav.getChildCount();i++){
                LinearLayout tab=(LinearLayout)nav.getChildAt(i);
                View icon=tab.getChildAt(0);TextView label=(TextView)tab.getChildAt(1);
                assertEquals(tab.getWidth(),icon.getLeft()+icon.getRight(),1);
                assertEquals(tab.getWidth(),label.getLeft()+label.getRight(),1);
                assertEquals(android.text.Layout.Alignment.ALIGN_CENTER,label.getLayout().getAlignment());
            }
        }
    }
    @Test public void paletteDefaultsToSystemAndRemembersChoice(){
        LedgerActivity a=Robolectric.buildActivity(LedgerActivity.class).setup().get();
        assertEquals(0,Appearance.selected(a));
        assertEquals(a.getColor(android.R.color.system_accent1_600),Appearance.swatch(a,0,false));
        assertEquals(a.getColor(android.R.color.system_accent1_200),Appearance.swatch(a,0,true));
        a.getPreferences(0).edit().putInt("accent",2).commit();
        assertEquals(2,Appearance.selected(a));
        assertNotEquals(Appearance.swatch(a,2,false),Appearance.swatch(a,2,true));
    }
}
