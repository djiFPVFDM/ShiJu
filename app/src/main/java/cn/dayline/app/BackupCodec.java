package cn.dayline.app;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Versioned, bounded backup. Validation and merge finish before one preferences commit. */
final class BackupCodec {
    static final int MAX_BYTES=8*1024*1024;
    private static final String FORMAT="shiju.backup";
    private BackupCodec(){}

    static byte[] export(SharedPreferences prefs)throws JSONException,IOException{
        synchronized(LibraryStore.LOCK){
            Map<String,?> snapshot=prefs.getAll();JSONObject settings=new JSONObject(),english=new JSONObject();
            for(Map.Entry<String,?> entry:snapshot.entrySet()){
                String key=entry.getKey();Object value=entry.getValue();
                if(isSetting(key)){validateSetting(key,value);settings.put(key,"background".equals(key)&&"image".equals(value)?"glow":value);}
                else if(isEnglish(key)){validateEnglish(key,value);english.put(key,value);}
            }
            LibraryStore store=new LibraryStore(prefs);JSONObject root=new JSONObject().put("format",FORMAT).put("version",1)
                .put("createdAt",System.currentTimeMillis()).put("favorites",new JSONArray(store.favorites()))
                .put("library",store.entries()).put("recent",new JSONArray(store.recent()))
                .put("settings",settings).put("english",english).put("review",new ReviewStore(prefs).all());
            byte[] bytes=root.toString(2).getBytes("UTF-8");
            if(bytes.length>MAX_BYTES)throw new IOException("备份超过 8 MB 上限");return bytes;
        }
    }
    static Plan read(InputStream input)throws IOException,JSONException{
        if(input==null)throw new IOException("无法打开备份");ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
        while((count=input.read(buffer))!=-1){if(bytes.size()+count>MAX_BYTES)throw new IOException("备份超过 8 MB 上限");bytes.write(buffer,0,count);}
        return parse(bytes.toString("UTF-8"));
    }
    static Plan parse(String text)throws JSONException{
        if(text.length()>MAX_BYTES)throw new JSONException("备份过大");checkDepth(text);JSONObject root=new JSONObject(text);
        if(!FORMAT.equals(root.optString("format"))||!(root.opt("version") instanceof Number)||root.getDouble("version")!=1)throw new JSONException("请选择拾句 JSON 备份（版本 1）");
        JSONObject entries=validateEntries(root.getJSONObject("library"));
        JSONArray favorites=validateIds(root.getJSONArray("favorites"),30000),recent=validateIds(root.getJSONArray("recent"),100);
        validateCustomRefs(favorites,entries);validateCustomRefs(recent,entries);
        JSONObject settings=root.getJSONObject("settings"),english=root.getJSONObject("english");
        for(Iterator<String> it=settings.keys();it.hasNext();){String key=it.next();validateSetting(key,settings.get(key));}
        for(Iterator<String> it=english.keys();it.hasNext();){String key=it.next();validateEnglish(key,english.get(key));}
        return new Plan(entries,favorites,recent,settings,english,ReviewStore.validate(root.getJSONObject("review")));
    }
    private static void checkDepth(String text)throws JSONException{
        int depth=0;boolean quoted=false,escaped=false;
        for(int i=0;i<text.length();i++){char c=text.charAt(i);if(quoted){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='"')quoted=false;}else if(c=='"')quoted=true;else if(c=='{'||c=='['){if(++depth>32)throw new JSONException("备份结构层级过深");}else if(c=='}'||c==']')depth--;}
    }
    private static void validateCustomRefs(JSONArray ids,JSONObject entries)throws JSONException{for(int i=0;i<ids.length();i++){int id=id(ids.get(i));if(id<0&&!entries.has(String.valueOf(id)))throw new JSONException("备份缺少摘抄内容");}}
    private static JSONArray validateIds(JSONArray raw,int max)throws JSONException{
        if(raw.length()>max)throw new JSONException("记录过多");Set<Integer> ids=new LinkedHashSet<>();for(int i=0;i<raw.length();i++)ids.add(id(raw.get(i)));return new JSONArray(ids);
    }
    private static int id(Object raw)throws JSONException{
        String text=String.valueOf(raw);if(!text.matches("-?[1-9][0-9]{0,9}"))throw new JSONException("句子编号无效");
        try{int id=Integer.parseInt(text);if(id==Integer.MIN_VALUE)throw new NumberFormatException();return id;}catch(NumberFormatException e){throw new JSONException("句子编号超出范围");}
    }
    private static JSONObject validateEntries(JSONObject raw)throws JSONException{
        if(raw.length()>LibraryStore.MAX_ENTRIES)throw new JSONException("收藏记录过多");JSONObject result=new JSONObject();int custom=0;
        for(Iterator<String> it=raw.keys();it.hasNext();){String key=it.next();int id=id(key);JSONObject entry=raw.getJSONObject(key),clean=new JSONObject();
            clean.put("folder",string(entry,"folder",40)).put("tags",LibraryStore.cleanTags(string(entry,"tags",220))).put("note",string(entry,"note",4000));
            if(id<0){custom++;String text=string(entry,"text",6000),uuid=string(entry,"uuid",80);if(text.isEmpty()||!uuid.matches("[A-Za-z0-9_-]{1,80}"))throw new JSONException("摘抄内容或标识缺失");
                clean.put("text",text).put("source",string(entry,"source",300)).put("author",string(entry,"author",200)).put("uuid",uuid);}
            result.put(String.valueOf(id),clean);
        }if(custom>LibraryStore.MAX_CUSTOM)throw new JSONException("摘抄过多");return result;
    }
    private static String string(JSONObject entry,String key,int max)throws JSONException{
        Object value=entry.has(key)?entry.get(key):"";if(!(value instanceof String))throw new JSONException("文字字段无效");return LibraryStore.limited((String)value,max);
    }
    private static boolean isSetting(String key){return java.util.Arrays.asList("theme","system_theme","custom_bg","custom_accent","background","shade","font_size","serif","category").contains(key);}
    private static void integer(Object value,long min,long max)throws JSONException{if(!(value instanceof Number)||((Number)value).doubleValue()!=((Number)value).longValue()||((Number)value).longValue()<min||((Number)value).longValue()>max)throw new JSONException("设置数值无效");}
    private static void validateSetting(String key,Object value)throws JSONException{
        if(!isSetting(key))throw new JSONException("备份含未知设置");
        if(key.equals("theme"))integer(value,0,5);else if(key.equals("shade"))integer(value,0,90);else if(key.equals("font_size"))integer(value,20,36);
        else if(key.equals("custom_bg")||key.equals("custom_accent"))integer(value,Integer.MIN_VALUE,Integer.MAX_VALUE);
        else if(key.equals("system_theme")||key.equals("serif")){if(!(value instanceof Boolean))throw new JSONException("开关设置无效");}
        else if(key.equals("background")){if(!(value instanceof String)||!((String)value).matches("solid|glow|image"))throw new JSONException("背景设置无效");}
        else if(!(value instanceof String)||!((String)value).matches("all|[a-l]"))throw new JSONException("分类无效");
    }
    private static boolean isEnglish(String key){return key.matches("english_(order|tense|clause|mode|reveal_[A-Za-z0-9_-]{1,80}|read_translation_[A-Za-z0-9_-]{1,80}|answer_v1_[A-Za-z0-9_-]{1,170}_(selected|submitted))");}
    private static void validateEnglish(String key,Object value)throws JSONException{
        if(!isEnglish(key))throw new JSONException("英语记录标识无效");
        if(key.endsWith("_selected")){integer(value,-1,3);return;}
        if(key.endsWith("_submitted")||key.startsWith("english_reveal_")||key.startsWith("english_read_translation_")){if(!(value instanceof Boolean))throw new JSONException("答题记录无效");return;}
        if(!(value instanceof String))throw new JSONException("筛选设置无效");String s=(String)value;
        String[] options=key.equals("english_order")?EnglishCorpus.ORDER_KEYS:key.equals("english_tense")?EnglishCorpus.TENSE_KEYS:key.equals("english_clause")?EnglishCorpus.CLAUSE_KEYS:new String[]{"daily","reading","review"};
        if(!java.util.Arrays.asList(options).contains(s))throw new JSONException("筛选设置无效");
    }
    static final class Plan{
        final JSONObject entries,settings,english,review;final JSONArray favorites,recent;
        Plan(JSONObject entries,JSONArray favorites,JSONArray recent,JSONObject settings,JSONObject english,JSONObject review){this.entries=entries;this.favorites=favorites;this.recent=recent;this.settings=settings;this.english=english;this.review=review;}
        int customCount(){int n=0;for(Iterator<String> it=entries.keys();it.hasNext();)if(it.next().startsWith("-"))n++;return n;}
        void restore(SharedPreferences prefs)throws JSONException,IOException{
            synchronized(LibraryStore.LOCK){
                LibraryStore store=new LibraryStore(prefs);JSONObject merged=store.entries();Map<Integer,Integer> remap=new HashMap<>();
                Map<String,Integer> contentIds=new HashMap<>();
                for(Quote q:store.customQuotes())contentIds.put(content(merged.getJSONObject(String.valueOf(q.id))),q.id);
                for(Iterator<String> it=entries.keys();it.hasNext();){String key=it.next();int source=Integer.parseInt(key),target=source;JSONObject incoming=entries.getJSONObject(key);
                    if(source<0){Integer same=contentIds.get(content(incoming));target=same==null?LibraryStore.nextId(merged):same;remap.put(source,target);contentIds.put(content(incoming),target);}
                    JSONObject existing=merged.optJSONObject(String.valueOf(target));
                    if(existing==null)existing=new JSONObject(incoming.toString());
                    else for(String field:new String[]{"folder","tags","note"})if(existing.optString(field).isEmpty())existing.put(field,incoming.optString(field));
                    merged.put(String.valueOf(target),existing);
                }
                validateEntries(merged);Set<String> ids=store.favorites();for(int i=0;i<favorites.length();i++)ids.add(String.valueOf(mapped(id(favorites.get(i)),remap)));
                if(ids.size()>30000)throw new JSONException("合并后收藏数量超过上限");
                LinkedHashSet<Integer> history=new LinkedHashSet<>(store.recent());for(int i=0;i<recent.length();i++)history.add(mapped(id(recent.get(i)),remap));JSONArray historyJson=new JSONArray();for(int n:history)if(historyJson.length()<100)historyJson.put(n);
                JSONObject reviews=new ReviewStore(prefs).all();for(Iterator<String> it=review.keys();it.hasNext();){String key=it.next();if(!reviews.has(key))reviews.put(key,review.get(key));}ReviewStore.validate(reviews);
                SharedPreferences.Editor edit=prefs.edit().putString(LibraryStore.ENTRIES,merged.toString()).putStringSet("favorites",ids).putString(LibraryStore.RECENT,historyJson.toString()).putString(ReviewStore.KEY,reviews.toString());
                for(Iterator<String> it=settings.keys();it.hasNext();){String key=it.next();Object value=settings.get(key);if(key.equals("background")&&value.equals("image"))value="glow";put(edit,key,value);}
                for(Iterator<String> it=english.keys();it.hasNext();){String key=it.next();put(edit,key,english.get(key));}
                if(!edit.commit())throw new IOException("备份未能写入，请检查设备存储空间");
            }
        }
        private static String content(JSONObject e)throws JSONException{return new JSONArray().put(e.optString("text")).put(e.optString("author")).put(e.optString("source")).toString();}
        private static int mapped(int id,Map<Integer,Integer> map){return map.containsKey(id)?map.get(id):id;}
        private static void put(SharedPreferences.Editor edit,String key,Object value)throws JSONException{if(value instanceof Boolean)edit.putBoolean(key,(Boolean)value);else if(value instanceof Number)edit.putInt(key,((Number)value).intValue());else if(value instanceof String)edit.putString(key,(String)value);else throw new JSONException("不支持的设置类型");}
    }
}
