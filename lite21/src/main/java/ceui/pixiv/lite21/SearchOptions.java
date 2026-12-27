package ceui.pixiv.lite21;

import android.net.Uri;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.*;

/** API-21 port of the illustration options in upstream SearchFilterV3 / API.searchIllust.
 * Query fields are sent to Pixiv; supported numeric/AI/type constraints also get a local fallback.
 * No premium account borrowing; Pixiv applies the signed-in account's actual entitlements. */
final class SearchOptions {
    String sort="date_desc", target="", ratio="", type="", start="", end="", tool="", lang="";
    int min=0,max=0,bucket=0,ai=0,resolution=0;
    AgeRating age=AgeRating.SAFE_ONLY;
    boolean excludeBookmarks=false, excludePotentialViolation=false;
    String url(String raw) {
        String word=raw.trim()+(bucket>0?" "+bucket+"users入り":"");
        Uri.Builder b=Uri.parse(PixivApi.API+"v1/search/illust").buildUpon();
        b.appendQueryParameter("filter","for_android").appendQueryParameter("word",word)
          .appendQueryParameter("sort",sort).appendQueryParameter("include_translated_tag_results","true")
          .appendQueryParameter("merge_plain_keyword_results","true");
        put(b,"search_target",target);put(b,"ratio_pattern",ratio);put(b,"content_type",type);
        put(b,"start_date",start);put(b,"end_date",end);put(b,"tool",tool);put(b,"lang",lang);
        if(min>0)put(b,"bookmark_num_min",""+min);
        if(max>0)put(b,"bookmark_num_max",""+max);
        if(ai==1)put(b,"search_ai_type","1");else if(ai==2)put(b,"search_ai_type","0");
        if(excludePotentialViolation)put(b,"include_potential_violation_works","false");
        if(resolution==1||resolution==2){String n=resolution==1?"3000":"1000";put(b,"width_min",n);put(b,"height_min",n);}
        if(resolution==2||resolution==3){String n=resolution==2?"2999":"999";put(b,"width_max",n);put(b,"height_max",n);}
        return b.build().toString();
    }
    static void put(Uri.Builder b,String key,String v){if(v!=null&&!v.isEmpty())b.appendQueryParameter(key,v);}
    boolean accepts(JSONObject j){
        if(!Artwork.show(j,age))return false;
        int n=j.optInt("total_bookmarks",-1),a=j.optInt("illust_ai_type",0),w=j.optInt("width"),h=j.optInt("height");
        if(n>=0&&((min>0&&n<min)||(max>0&&n>max)))return false;
        if((ai==1&&a==2)||(ai==2&&a!=2)||(excludeBookmarks&&j.optBoolean("is_bookmarked")))return false;
        String t=j.optString("type");
        if(!type.isEmpty()&&!(type.equals(t)||("illust_and_ugoira".equals(type)&&("illust".equals(t)||"ugoira".equals(t)))))return false;
        if(w>0&&h>0){
           if(("landscape".equals(ratio)&&w<=h)||("portrait".equals(ratio)&&h<=w)||("square".equals(ratio)&&w!=h))return false;
           if(resolution==1&&(w<3000||h<3000)||resolution==2&&(w<1000||h<1000||w>2999||h>2999)||resolution==3&&(w>999||h>999))return false;
        }
        return true;
    }
    static boolean dateValid(String s){if(s.isEmpty())return true;try{
        if(!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))return false;
        SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);f.parse(s);return true;
    }catch(Exception e){return false;}}
    int count(){return (sort.equals("date_desc")?0:1)+(target.isEmpty()?0:1)+(ratio.isEmpty()?0:1)+(type.isEmpty()?0:1)+(start.isEmpty()&&end.isEmpty()?0:1)+(min==0&&max==0?0:1)+(bucket==0?0:1)+(!tool.isEmpty()?1:0)+(!lang.isEmpty()?1:0)+(ai==0?0:1)+(resolution==0?0:1)+(excludeBookmarks?1:0)+(excludePotentialViolation?1:0)+(age==AgeRating.SAFE_ONLY?0:1);}
}
