package ceui.pixiv.lite21;

import org.json.JSONObject;

/** Client-side filtering by Pixiv's own x_restrict metadata, not tags nor sanity_level.
 * API and account access rules are unchanged. No attempt is made to obtain works the
 * signed-in account is not entitled to receive. Unknown classifications are omitted. */
enum AgeRating {
    SAFE_ONLY("全年龄"), ALL("全部（账号允许）"), R18("R-18"), R18G("R-18G"), RESTRICTED("R-18 / R-18G");
    final String label;
    AgeRating(String label){this.label=label;}
    static String[] labels(){
        AgeRating[] all=values();String[] labels=new String[all.length];
        for(int i=0;i<all.length;i++)labels[i]=all[i].label;
        return labels;
    }
    static AgeRating parse(String name){
        if(name!=null)try{return valueOf(name);}catch(IllegalArgumentException ignored){}
        return SAFE_ONLY;
    }
    static int classification(JSONObject work){
        // Align with upstream R18Mode: missing/null x_restrict is treated as 0.
        return work.isNull("x_restrict")?0:work.optInt("x_restrict",-1);
    }
    boolean accepts(int code){
        if(code<0||code>2)return false;
        switch(this){
            case ALL: return true;
            case R18: return code==1;
            case R18G: return code==2;
            case RESTRICTED: return code==1||code==2;
            default: return code==0;
        }
    }
    static String classificationLabel(int code){
        if(code==0)return "全年龄";
        if(code==1)return "R-18";
        if(code==2)return "R-18G";
        return "未知分级";
    }
}
