package ceui.pixiv.lite21;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;

final class Ui {
    static final int PAPER=0xFFF8F7FC, INK=0xFF262331, MUTED=0xFF716C80;
    static final int BLUE=0xFF6A4BC5, WHITE=Color.WHITE, TINT=0xFFEAE2FF, ON_TINT=0xFF493478;
    static int dp(Context c,float v){return (int)(v*c.getResources().getDisplayMetrics().density+0.5f);}
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    static TextView text(Context c,String s,int size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    static Button button(Context c,String s){
        Button b=new Button(c);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(dp(c,48));b.setTextColor(ON_TINT);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x226A4BC5),rounded(c,TINT,24),null));b.setPadding(dp(c,12),0,dp(c,12),0);return b;
    }
    static Button primary(Context c,String s){Button b=button(c,s);b.setTextColor(WHITE);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),rounded(c,BLUE,24),null));return b;}
    static Button glass(Context c,String s){Button b=button(c,s);b.setTextColor(Color.WHITE);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),rounded(c,0xD92B2935,24),null));return b;}
    static GradientDrawable rounded(Context c,int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
    }
    static void pad(View v,int n){int p=dp(v.getContext(),n);v.setPadding(p,p,p,p);}
    static void error(Activity a,String message){if(!a.isFinishing())Toast.makeText(a,message,Toast.LENGTH_LONG).show();}
    static String safeError(Exception e){
        if(e instanceof PixivApi.HttpError)return e.getMessage();
        if(e instanceof java.net.UnknownHostException)return "无法解析 Pixiv 域名，请检查网络";
        if(e instanceof java.net.SocketTimeoutException)return "连接超时，请重试";
        if(e instanceof javax.net.ssl.SSLException)return "系统 TLS 或证书验证失败，请检查设备日期和系统证书";
        if(e instanceof java.io.IOException)return "请求失败："+(e.getMessage()==null?"请重试":e.getMessage());
        return "操作失败，请重试；不会忽略系统证书校验";
    }
}
