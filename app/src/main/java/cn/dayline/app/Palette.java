package cn.dayline.app;

import android.graphics.Color;

final class Palette {
    static Palette resolve(android.content.Context context,android.content.SharedPreferences prefs){
        boolean follow=prefs.getBoolean("system_theme",false);
        boolean night=(context.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if(follow&&night)return ALL[4];
        int index=Math.max(0,Math.min(ALL.length,prefs.getInt("theme",0)));
        if(follow&&index==4)index=0;
        Palette result=index==ALL.length?custom(prefs.getInt("custom_bg",0xFFF7F5F0),prefs.getInt("custom_accent",0xFF7863A6)):ALL[index];
        return follow&&result.dark?ALL[0]:result;
    }
    final String name;
    final int bg, card, text, muted, accent, soft, line;
    final boolean dark;
    Palette(String name, String bg, String card, String text, String muted,
            String accent, String soft, String line, boolean dark) {
        this.name=name; this.bg=Color.parseColor(bg); this.card=Color.parseColor(card);
        this.text=Color.parseColor(text); this.muted=Color.parseColor(muted);
        this.accent=Color.parseColor(accent); this.soft=Color.parseColor(soft);
        this.line=Color.parseColor(line); this.dark=dark;
    }
    static final Palette[] ALL={
        new Palette("纸间", "#F7F5F0", "#FFFEFC", "#302C38", "#77717F", "#7863A6", "#ECE7F4", "#E6E1E9", false),
        new Palette("松风", "#F0F5F1", "#FBFEFC", "#263B32", "#657C70", "#45755F", "#DFEDE4", "#DCE5DF", false),
        new Palette("暮紫", "#F3F0F8", "#FEFCFF", "#3D3150", "#85768E", "#8763AB", "#E9DEF2", "#E4DCEC", false),
        new Palette("落日", "#FBF1E9", "#FFFCF8", "#48372F", "#92786A", "#AD6A48", "#F5E2D3", "#EBDDD3", false),
        new Palette("夜航", "#191C24", "#242834", "#EBE8F2", "#ABA8BB", "#B9A5E5", "#373148", "#3A3B4A", true)
    };
    int onAccent() { return luminance(accent)>.179?Color.rgb(25,25,25):Color.WHITE; }
    static Palette custom(int bg,int accent) {
        boolean dark=luminance(bg)<.179;
        int text=dark?Color.WHITE:Color.BLACK;
        int safe=accent;
        for(int i=0;i<20 && contrast(safe,bg)<3.5;i++)safe=blend(safe,dark?Color.WHITE:Color.BLACK,.1f);
        return new Palette("自定",hex(bg),hex(blend(bg,Color.WHITE,dark?.035f:.45f)),hex(text),hex(blend(bg,text,.85f)),hex(safe),hex(blend(bg,safe,.12f)),hex(blend(bg,text,.16f)),dark);
    }
    private static String hex(int c) { return String.format(java.util.Locale.ROOT,"#%06X",c&0xFFFFFF); }
    private static int blend(int a,int b,float t) { return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),Math.round(Color.green(a)*(1-t)+Color.green(b)*t),Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t)); }
    private static double luminance(int c) { return .2126*linear(Color.red(c)/255d)+.7152*linear(Color.green(c)/255d)+.0722*linear(Color.blue(c)/255d); }
    private static double linear(double c) { return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4); }
    private static double contrast(int a,int b) { double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05); }
}
