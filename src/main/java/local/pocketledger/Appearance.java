package local.pocketledger;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.util.TypedValue;

final class Appearance {
    static final String[] NAMES={"Android system","Ocean","Violet","Rose","Amber","Jade"};
    private static final int[] LIGHT={R.style.AccentSystemLight,R.style.AccentOceanLight,R.style.AccentVioletLight,R.style.AccentRoseLight,R.style.AccentAmberLight,R.style.AccentJadeLight};
    private static final int[] DARK={R.style.AccentSystemDark,R.style.AccentOceanDark,R.style.AccentVioletDark,R.style.AccentRoseDark,R.style.AccentAmberDark,R.style.AccentJadeDark};

    static int selected(Activity a){
        int index=a.getSharedPreferences("LedgerActivity",0).getInt("accent",0);
        return index>=0 && index<NAMES.length ? index : 0;
    }
    private static int overlay(int index,boolean dark){
        return index==0 && Build.VERSION.SDK_INT<31 ? 0 : (dark?DARK:LIGHT)[index];
    }
    static int swatch(Activity a,int index,boolean dark){
        // Start from the platform theme so switching back to System also works on older Android.
        android.content.res.Resources.Theme theme=a.getResources().newTheme();
        theme.applyStyle(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar,true);
        int style=overlay(index,dark);
        if(style!=0)theme.applyStyle(style,true);
        TypedValue color=new TypedValue();
        theme.resolveAttribute(android.R.attr.colorAccent,color,true);
        return color.resourceId!=0?a.getColor(color.resourceId):color.data;
    }
    static void apply(Activity a,boolean dark){
        int style=overlay(selected(a),dark);
        if(style!=0)a.getTheme().applyStyle(style,true);
    }
    static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
            Math.round(Color.green(a)*(1-t)+Color.green(b)*t),Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
    static int foreground(int color){return Color.luminance(color)>0.179?Color.BLACK:Color.WHITE;}
}
