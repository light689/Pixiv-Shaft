package ceui.pixiv.lite21;

import android.app.*;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import android.content.Context;

/** V3-style bottom sheet, based on upstream filter dimensions; uses real native API21 widgets. */
final class FilterSheet {
    interface Apply {void apply(SearchOptions options);}
    static void show(final Activity a,SearchOptions old,final Apply cb){
        final Dialog d=new Dialog(a);
        LinearLayout root=Ui.column(a);root.setBackground(Ui.rounded(a,Ui.WHITE,28));Ui.pad(root,18);
        TextView title=Ui.text(a,"高级筛选",24,Ui.INK,true);root.addView(title);
        root.addView(Ui.text(a,"按条件查找插画、漫画与动图 · 人气排序遵循账号权限",13,Ui.MUTED,false));
        ScrollView scroll=new ScrollView(a);LinearLayout form=Ui.column(a);scroll.addView(form);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        final String[] sorts={"date_desc","date_asc","popular_desc","popular_male_desc","popular_female_desc"};
        final String[] targets={"","exact_match_for_tags","title_and_caption"};
        final String[] ratios={"","landscape","portrait","square"};
        final String[] types={"","illust_and_ugoira","illust","manga","ugoira"};
        final Spinner sort=choice(a,form,"排序",new String[]{"最新","最早","人气 · 会员","男性向人气 · 会员","女性向人气 · 会员"},idx(sorts,old.sort));
        final Spinner target=choice(a,form,"匹配范围",new String[]{"标签 / 关键词","标签完全一致","标题与简介"},idx(targets,old.target));
        final Spinner type=choice(a,form,"作品类别",new String[]{"全部","插画与动图","插画","漫画","动图"},idx(types,old.type));
        final Spinner ratio=choice(a,form,"纵横比",new String[]{"不限","横图","竖图","正方形"},idx(ratios,old.ratio));
        final Spinner res=choice(a,form,"分辨率",new String[]{"不限","≥ 3000","1000–2999","≤ 999"},old.resolution);
        final Spinner age=choice(a,form,"年龄分级",AgeRating.labels(),old.age.ordinal());
        form.addView(Ui.text(a,"仅筛选当前 Pixiv 账号有权浏览的作品，不改变账号年龄或访问设置。",12,Ui.MUTED,false));
        final Spinner ai=choice(a,form,"AI 作品",new String[]{"全部","屏蔽 AI","仅看 AI"},old.ai);
        final EditText min=field(a,form,"收藏数下限（不限留空）",old.min>0?""+old.min:"",true);
        final EditText max=field(a,form,"收藏数上限（不限留空）",old.max>0?""+old.max:"",true);
        final String[] buckets={"0","500","1000","2000","5000","7500","10000","20000","50000","100000"};
        final Spinner bucket=choice(a,form,"Xusers入り 标签",new String[]{"不限","500","1000","2000","5000","7500","10000","20000","50000","100000"},idx(buckets,""+old.bucket));
        final EditText start=field(a,form,"开始日期 YYYY-MM-DD",old.start,false),end=field(a,form,"结束日期 YYYY-MM-DD",old.end,false);
        final EditText tool=field(a,form,"绘图工具（Pixiv 工具名称）",old.tool,false);
        final EditText lang=field(a,form,"语言代码（如 ja、en、zh）",old.lang,false);
        final CheckBox hide=new CheckBox(a);hide.setText("过滤已收藏");hide.setTextColor(Ui.INK);hide.setChecked(old.excludeBookmarks);form.addView(hide);
        final CheckBox violation=new CheckBox(a);violation.setText("不显示可能妨碍搜索的作品");violation.setTextColor(Ui.INK);violation.setChecked(old.excludePotentialViolation);form.addView(violation);
        LinearLayout actions=Ui.row(a);Button clear=Ui.button(a,"重置");Button apply=Ui.primary(a,"应用筛选");actions.addView(clear,new LinearLayout.LayoutParams(0,-2,1));actions.addView(apply,new LinearLayout.LayoutParams(0,-2,2));root.addView(actions);
        clear.setOnClickListener(new View.OnClickListener(){public void onClick(View v){d.dismiss();cb.apply(new SearchOptions());}});
        apply.setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{
            SearchOptions o=new SearchOptions();o.sort=sorts[sort.getSelectedItemPosition()];o.target=targets[target.getSelectedItemPosition()];
            o.type=types[type.getSelectedItemPosition()];o.ratio=ratios[ratio.getSelectedItemPosition()];o.resolution=res.getSelectedItemPosition();o.ai=ai.getSelectedItemPosition();o.age=AgeRating.values()[age.getSelectedItemPosition()];
            o.min=integer(min);o.max=integer(max);o.bucket=Integer.parseInt(buckets[bucket.getSelectedItemPosition()]);
            o.start=value(start);o.end=value(end);o.tool=value(tool);o.lang=value(lang);
            if(!SearchOptions.dateValid(o.start)||!SearchOptions.dateValid(o.end)||(!o.start.isEmpty()&&!o.end.isEmpty()&&o.start.compareTo(o.end)>0) || (o.max>0&&o.max<o.min))throw new IllegalArgumentException();
            o.excludeBookmarks=hide.isChecked();o.excludePotentialViolation=violation.isChecked();d.dismiss();cb.apply(o);
          }catch(Exception e){Ui.error(a,"请检查日期、收藏数及上下限");}}});
        d.setContentView(root);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(-1,Math.min(a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,32),Ui.dp(a,640)));w.setGravity(Gravity.BOTTOM);}
        d.show();if(w!=null)w.setLayout(-1,Math.min(a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,32),Ui.dp(a,640)));
    }
    static int idx(String[] a,String v){for(int i=0;i<a.length;i++)if(a[i].equals(v))return i;return 0;}
    static Spinner choice(Activity a,LinearLayout f,String title,String[] labels,int selected){
        f.addView(Ui.text(a,title,15,Ui.MUTED,true));Spinner s=new Spinner(a);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(adapter);s.setSelection(selected);s.setMinimumHeight(Ui.dp(a,48));f.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;
    }
    static EditText field(Activity a,LinearLayout f,String title,String value,boolean number){
        f.addView(Ui.text(a,title,15,Ui.MUTED,true));EditText e=new EditText(a);e.setSingleLine();e.setTextColor(Ui.INK);e.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT);e.setText(value);f.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
    }
    static String value(EditText e){return e.getText().toString().trim();}
    static int integer(EditText e){String v=value(e);return v.isEmpty()?0:Integer.parseInt(v);}
}
