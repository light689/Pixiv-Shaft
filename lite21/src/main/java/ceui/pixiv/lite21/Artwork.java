package ceui.pixiv.lite21;

import org.json.*;
import ceui.lisa.models.ImageUrlsBean;
import ceui.lisa.models.TagsBean;
import java.util.*;

/** Uses the upstream GPL image/tag beans and maps only the fields shown in Lite. */
final class Artwork {
    final long id,artistId;
    final int ageCode;
    final String title,artist,caption,type,small;
    final ArrayList<ImageUrlsBean> pages=new ArrayList<>();
    final ArrayList<TagsBean> tags=new ArrayList<>();
    boolean bookmarked;
    Artwork(JSONObject j){
        id=j.optLong("id"); ageCode=AgeRating.classification(j); title=j.optString("title","无标题"); type=j.optString("type","illust");
        JSONObject u=j.optJSONObject("user");
        artist=u==null?"":u.optString("name");artistId=u==null?0:u.optLong("id");
        caption=j.optString("caption");bookmarked=j.optBoolean("is_bookmarked");
        ImageUrlsBean thumb=bean(j.optJSONObject("image_urls"));
        small=first(thumb.getSquare_medium(),thumb.getMedium(),thumb.getLarge());
        JSONArray list=j.optJSONArray("meta_pages");
        if(list!=null)for(int i=0;i<list.length();i++){
            JSONObject p=list.optJSONObject(i);if(p!=null)pages.add(bean(p.optJSONObject("image_urls")));
        }
        if(pages.isEmpty()){
            JSONObject m=j.optJSONObject("meta_single_page");
            if(m!=null)thumb.setOriginal(m.optString("original_image_url"));
            pages.add(thumb);
        }
        JSONArray raw=j.optJSONArray("tags");if(raw!=null)for(int i=0;i<raw.length();i++){
            JSONObject t=raw.optJSONObject(i);if(t!=null){TagsBean tag=new TagsBean();tag.setName(t.optString("name"));tag.setTranslated_name(t.optString("translated_name"));tags.add(tag);}
        }
    }
    static boolean show(JSONObject j) { return show(j,AgeRating.SAFE_ONLY); }
    static boolean show(JSONObject j,AgeRating age) { return j.optLong("id")>0 && j.optBoolean("visible",true) && age.accepts(AgeRating.classification(j)); }
    private static ImageUrlsBean bean(JSONObject j){
        ImageUrlsBean b=new ImageUrlsBean();if(j!=null){
            b.setSquare_medium(j.optString("square_medium"));b.setMedium(j.optString("medium"));b.setLarge(j.optString("large"));b.setOriginal(j.optString("original"));
        }return b;
    }
    String display(int i){ImageUrlsBean p=pages.get(i);return first(p.getLarge(),p.getMedium(),p.getOriginal(),p.getSquare_medium());}
    String original(int i){ImageUrlsBean p=pages.get(i);return first(p.getOriginal(),p.getLarge(),p.getMedium(),p.getSquare_medium());}
    static String first(String... values){for(String v:values)if(v!=null&&!v.isEmpty())return v;return "";}
}
