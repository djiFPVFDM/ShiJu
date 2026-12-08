package cn.dayline.app;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Exercises the production codec and store, with only Android persistence substituted. */
public final class LibraryBackupTest {
    private static int checks;
    public static void main(String[] args)throws Exception{
        MemoryPrefs origin=new MemoryPrefs();LibraryStore library=new LibraryStore(origin);
        origin.edit().putStringSet("favorites",new HashSet<>(java.util.Arrays.asList("12","25"))).putInt("theme",4).putInt("font_size",36).putBoolean("serif",false).putString("background","image").putString("image_uri","content://private/photo").putString("english_mode","review").putString("english_order","all").putInt("english_answer_v1_reading_1_q1_selected",2).putBoolean("english_answer_v1_reading_1_q1_submitted",true).apply();
        Quote custom=library.saveCustom(null,"慢一点，听见春天。🌿","自己","日记");
        check(custom.id<0,"custom IDs never collide with bundled IDs");check(library.isFavorite(custom.id),"custom automatically saved");
        library.annotate(custom.id,"春日","治愈,治愈；绿意","今天路过一棵树。");
        check(library.tags(custom.id).equals("治愈，绿意"),"tags normalize and deduplicate");
        library.annotate(12,"文学","写作","备份里的笔记");library.remember(12);library.remember(custom.id);library.remember(12);
        check(library.recent().size()==2&&library.recent().get(0)==12,"recent order and dedup");
        for(int i=1;i<=130;i++)library.remember(i);check(library.recent().size()==100&&library.recent().get(0)==130,"recent cap");library.remember(custom.id);
        new ReviewStore(origin).add("lesson:en_001");new ReviewStore(origin).grade("question:reading_1:q1",true);
        byte[] bytes=BackupCodec.export(origin);String json=new String(bytes,StandardCharsets.UTF_8);
        check(!json.contains("content://private")&&!json.contains("image_uri"),"device URI is never exported");
        BackupCodec.Plan plan=BackupCodec.read(new ByteArrayInputStream(bytes));check(plan.customCount()==1&&plan.favorites.length()==3,"roundtrip counts");
        MemoryPrefs restored=new MemoryPrefs();plan.restore(restored);LibraryStore restoredLibrary=new LibraryStore(restored);
        check(restoredLibrary.customQuotes().size()==1,"custom text restored");Quote returned=restoredLibrary.customQuotes().get(0);
        check(returned.text.equals(custom.text)&&returned.author.equals(custom.author)&&returned.source.equals(custom.source),"Unicode and attribution preserved");
        check(restoredLibrary.note(returned.id).equals("今天路过一棵树。"),"annotation restored");
        check(restored.getInt("theme",-1)==4&&restored.getInt("font_size",-1)==36&&!restored.getBoolean("serif",true),"typed preferences restore");
        check(restored.getString("background","").equals("glow"),"photo background gracefully falls back");
        check(restored.getInt("english_answer_v1_reading_1_q1_selected",-1)==2&&restored.getBoolean("english_answer_v1_reading_1_q1_submitted",false),"reading progress restore");
        check(new ReviewStore(restored).all().length()==2,"review schedule restore");
        restoredLibrary.annotate(12,"本地文件夹","本地","我后来补的笔记");
        plan.restore(restored);plan.restore(restored);
        check(restoredLibrary.customQuotes().size()==1&&restoredLibrary.favorites().size()==3,"repeat import is idempotent");
        check(restoredLibrary.note(12).equals("我后来补的笔记"),"existing note preserved");
        MemoryPrefs collision=new MemoryPrefs();LibraryStore collisionLibrary=new LibraryStore(collision);Quote other=collisionLibrary.saveCustom(null,"另一条自己的摘抄","","");
        check(other.id==custom.id,"test starts with colliding IDs");plan.restore(collision);plan.restore(collision);
        check(collisionLibrary.customQuotes().size()==2,"colliding custom IDs remapped once");
        check(collisionLibrary.customById(other.id).text.equals(other.text),"existing custom entry never overwritten");
        Quote incoming=null;for(Quote q:collisionLibrary.customQuotes())if(q.text.equals(custom.text))incoming=q;
        check(incoming!=null&&incoming.id!=other.id&&collisionLibrary.isFavorite(incoming.id),"favorite foreign keys remapped");
        check(collisionLibrary.note(incoming.id).equals("今天路过一棵树。")&&collisionLibrary.recent().contains(incoming.id),"notes and recent keys remapped");
        collisionLibrary.deleteCustom(incoming.id);check(collisionLibrary.customById(incoming.id)==null&&!collisionLibrary.isFavorite(incoming.id)&&!collisionLibrary.recent().contains(incoming.id),"delete removes linked data");
        boolean guarded=false;try{library.saveCustom(new Quote(42,"built-in","","","i"),"edited","","");}catch(JSONException e){guarded=true;}check(guarded,"bundled quote cannot be rewritten");
        check(LibraryStore.cleanTags("green,moon").equals("green，moon"),"Latin tag n is preserved");
        check(LibraryStore.cleanTags("one\ntwo").equals("one，two"),"newline separates tags");
        reject(json,root->root.put("format","other"));reject(json,root->root.put("version",2));reject(json,root->root.put("version","1"));
        reject(json,root->root.getJSONObject("settings").put("font_size",500));reject(json,root->root.getJSONObject("settings").put("font_size",25.5));
        reject(json,root->root.getJSONObject("settings").put("system_theme","true"));reject(json,root->root.getJSONObject("settings").put("image_uri","file:///private"));
        reject(json,root->root.getJSONObject("settings").put("category","personal"));
        reject(json,root->root.getJSONObject("english").put("english_order","invalid"));
        reject(json,root->root.getJSONObject("english").put("english_answer_v1_reading_1_q1_selected",4));
        reject(json,root->root.getJSONObject("library").getJSONObject(String.valueOf(custom.id)).put("text",""));
        reject(json,root->root.getJSONObject("library").getJSONObject(String.valueOf(custom.id)).put("note",400));
        reject(json,root->root.getJSONObject("library").getJSONObject(String.valueOf(custom.id)).put("uuid","../bad"));
        reject(json,root->root.getJSONArray("favorites").put("-999"));reject(json,root->root.getJSONArray("favorites").put("0"));
        reject(json,root->root.getJSONArray("favorites").put("2147483648"));
        reject(json,root->root.getJSONObject("review").getJSONObject("lesson:en_001").put("stage",9));
        reject(json,root->root.getJSONObject("review").getJSONObject("lesson:en_001").put("due",-1));
        reject(json,root->root.getJSONObject("review").put("not:a:valid:key",new JSONObject().put("stage",0).put("due",0)));
        boolean deep=false;try{BackupCodec.parse(new String(new char[100]).replace('\0','['));}catch(JSONException e){deep=true;}check(deep,"nesting bounded before parsing");
        boolean oversized=false;try{BackupCodec.read(new ByteArrayInputStream(new byte[BackupCodec.MAX_BYTES+1]));}catch(java.io.IOException e){oversized=true;}check(oversized,"stream limit enforced");
        long now=1700000000000L;int stage=0;int[] days={1,3,7,14,30};for(int d:days){stage=ReviewSchedule.stage(stage,true);check(ReviewSchedule.due(now,stage)==now+d*86400000L,"review interval "+d);}
        check(ReviewSchedule.stage(stage,true)==5&&ReviewSchedule.stage(stage,false)==0&&ReviewSchedule.due(now,0)==now,"review clamps and resets");
        new ReviewStore(restored).grade("lesson:en_001",true);int preserved=new ReviewStore(restored).all().getJSONObject("lesson:en_001").getInt("stage");plan.restore(restored);
        check(new ReviewStore(restored).all().getJSONObject("lesson:en_001").getInt("stage")==preserved,"existing review schedule preserved");
        System.out.println("LibraryBackupTest PASS ("+checks+" checks)");
    }
    interface Change {void run(JSONObject root)throws Exception;}
    static void reject(String json,Change change)throws Exception{JSONObject root=new JSONObject(json);change.run(root);boolean rejected=false;try{BackupCodec.parse(root.toString());}catch(JSONException e){rejected=true;}check(rejected,"malformed backup rejected");}
    static void check(boolean result,String message){checks++;if(!result)throw new AssertionError(message);}
    static final class MemoryPrefs implements SharedPreferences{
        final Map<String,Object> values=new HashMap<>();
        public Map<String,?> getAll(){return new HashMap<>(values);}
        public String getString(String k,String d){return values.containsKey(k)?(String)values.get(k):d;}
        @SuppressWarnings("unchecked") public Set<String> getStringSet(String k,Set<String> d){return values.containsKey(k)?new HashSet<>((Set<String>)values.get(k)):d;}
        public int getInt(String k,int d){return values.containsKey(k)?(Integer)values.get(k):d;}
        public long getLong(String k,long d){return values.containsKey(k)?(Long)values.get(k):d;}
        public float getFloat(String k,float d){return values.containsKey(k)?(Float)values.get(k):d;}
        public boolean getBoolean(String k,boolean d){return values.containsKey(k)?(Boolean)values.get(k):d;}
        public boolean contains(String k){return values.containsKey(k);}
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){}public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){}
        public Editor edit(){return new Editor(){final Map<String,Object> pending=new HashMap<>();boolean clear;
            public Editor putString(String k,String v){pending.put(k,v);return this;}public Editor putStringSet(String k,Set<String> v){pending.put(k,new HashSet<>(v));return this;}
            public Editor putInt(String k,int v){pending.put(k,v);return this;}public Editor putLong(String k,long v){pending.put(k,v);return this;}public Editor putFloat(String k,float v){pending.put(k,v);return this;}public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}
            public Editor remove(String k){pending.put(k,null);return this;}public Editor clear(){clear=true;return this;}
            public boolean commit(){if(clear)values.clear();for(Map.Entry<String,Object> e:pending.entrySet())if(e.getValue()==null)values.remove(e.getKey());else values.put(e.getKey(),e.getValue());return true;}public void apply(){commit();}};}
    }
}
