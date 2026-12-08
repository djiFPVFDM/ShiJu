package cn.dayline.app;

import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Iterator;

final class ReviewStore {
    static final String KEY="study_review_v1";
    private final SharedPreferences prefs;
    ReviewStore(SharedPreferences prefs){this.prefs=prefs;}
    JSONObject all(){return LibraryStore.object(prefs.getString(KEY,"{}"));}
    boolean contains(String id){return all().has(id);}
    void add(String id){if(!contains(id))grade(id,false);}
    void remove(String id){synchronized(LibraryStore.LOCK){JSONObject rows=all();rows.remove(id);prefs.edit().putString(KEY,rows.toString()).apply();}}
    void grade(String id,boolean remembered){
        synchronized(LibraryStore.LOCK){
            try{JSONObject rows=all(),old=rows.optJSONObject(id);int stage=ReviewSchedule.stage(old==null?0:old.optInt("stage"),remembered);
                rows.put(id,new JSONObject().put("stage",stage).put("due",ReviewSchedule.due(System.currentTimeMillis(),stage)));prefs.edit().putString(KEY,rows.toString()).apply();
            }catch(JSONException e){throw new IllegalStateException(e);}
        }
    }
    static JSONObject validate(JSONObject rows)throws JSONException{
        if(rows.length()>10000)throw new JSONException("复习记录过多");JSONObject clean=new JSONObject();
        for(Iterator<String> it=rows.keys();it.hasNext();){String id=it.next();if(!id.matches("(lesson:[A-Za-z0-9_-]{1,80}|question:[A-Za-z0-9_-]{1,80}:[A-Za-z0-9_-]{1,80})"))throw new JSONException("复习标识无效");
            JSONObject r=rows.getJSONObject(id);Object s=r.get("stage"),d=r.get("due");
            if(!(s instanceof Number)||((Number)s).doubleValue()!=r.getInt("stage")||r.getInt("stage")<0||r.getInt("stage")>5||!(d instanceof Number)||((Number)d).doubleValue()!=r.getLong("due")||r.getLong("due")<0||r.getLong("due")>4102444800000L)throw new JSONException("复习日期或阶段无效");
            clean.put(id,new JSONObject().put("stage",r.getInt("stage")).put("due",r.getLong("due")));
        }return clean;
    }
}
