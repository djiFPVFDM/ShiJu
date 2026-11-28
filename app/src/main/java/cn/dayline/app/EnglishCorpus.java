package cn.dayline.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Fixed, validated teaching content. No generated or inferred answer keys. */
final class EnglishCorpus {
    static final String[] ORDER_KEYS={"all","normal","question","inversion"};
    static final String[] ORDER_LABELS={"全部","陈述语序","疑问语序","倒装语序"};
    static final String[] TENSE_KEYS={"all","present_simple","present_continuous","present_perfect","past_simple","past_continuous","past_perfect","future_simple","future_perfect"};
    static final String[] TENSE_LABELS={"全部","一般现在","现在进行","现在完成","一般过去","过去进行","过去完成","一般将来","将来完成"};
    static final String[] CLAUSE_KEYS={"all","none","relative","object","adverbial","subject","predicative"};
    static final String[] CLAUSE_LABELS={"全部","无从句","定语从句","宾语从句","状语从句","主语从句","表语从句"};
    final int version;
    final List<Lesson> lessons;
    final List<Passage> reading;
    private static volatile EnglishCorpus cached;
    private EnglishCorpus(int version,List<Lesson> lessons,List<Passage> reading) {
        this.version=version;this.lessons=Collections.unmodifiableList(lessons);this.reading=Collections.unmodifiableList(reading);
    }
    static EnglishCorpus load(Context context) throws IOException,JSONException {
        EnglishCorpus result=cached;
        if(result!=null)return result;
        synchronized(EnglishCorpus.class) {
            if(cached!=null)return cached;
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream input=context.getAssets().open("english.json")) {
                byte[] buffer=new byte[8192];int n;
                while((n=input.read(buffer))!=-1) {if(bytes.size()+n>4*1024*1024)throw new IOException("English corpus is too large");bytes.write(buffer,0,n);}
            }
            JSONObject root=new JSONObject(bytes.toString("UTF-8"));
            int version=integer(root,"version");
            if(version!=1)throw new JSONException("Unsupported English content version");
            JSONArray rows=root.getJSONArray("lessons"),passages=root.getJSONArray("reading");
            if(rows.length()==0||passages.length()==0)throw new JSONException("English content is empty");
            List<Lesson> lessons=new ArrayList<>();List<Passage> reading=new ArrayList<>();
            Set<String> lessonIds=new HashSet<>(),passageIds=new HashSet<>();
            for(int i=0;i<rows.length();i++){
                JSONObject o=rows.getJSONObject(i);String id=identifier(o,"id");
                if(!lessonIds.add(id))throw new JSONException("Duplicate lesson ID");
                String order=member(o,"order",ORDER_KEYS),tense=member(o,"tense",TENSE_KEYS),clause=member(o,"clause",CLAUSE_KEYS);
                lessons.add(new Lesson(id,required(o,"text"),required(o,"translation"),order,tense,clause,required(o,"pattern"),required(o,"explanation")));
            }
            for(int i=0;i<passages.length();i++){
                JSONObject o=passages.getJSONObject(i);String id=identifier(o,"id");
                if(!passageIds.add(id))throw new JSONException("Duplicate passage ID");
                String text=required(o,"text");JSONArray qa=o.getJSONArray("questions");
                if(qa.length()==0||qa.length()>12)throw new JSONException("Invalid question count");
                List<Question> questions=new ArrayList<>();Set<String> ids=new HashSet<>();
                for(int j=0;j<qa.length();j++){
                    JSONObject q=qa.getJSONObject(j);String qid=identifier(q,"id");if(!ids.add(qid))throw new JSONException("Duplicate question ID");
                    JSONArray a=q.getJSONArray("options");if(a.length()!=4)throw new JSONException("Each question needs four options");
                    List<String> options=new ArrayList<>();Set<String> unique=new HashSet<>();
                    for(int k=0;k<a.length();k++){Object raw=a.get(k);if(!(raw instanceof String))throw new JSONException("Option must be text");String s=((String)raw).trim();if(s.isEmpty()||!unique.add(s))throw new JSONException("Missing or duplicate option");options.add(s);}
                    int answer=integer(q,"answerIndex");if(answer<0||answer>=options.size())throw new JSONException("Answer out of range");
                    String evidence=required(q,"evidence");if(!text.contains(evidence))throw new JSONException("Answer evidence is absent from passage");
                    questions.add(new Question(qid,required(q,"prompt"),options,answer,evidence,required(q,"explanation")));
                }
                reading.add(new Passage(id,required(o,"title"),text,required(o,"translation"),questions));
            }
            cached=new EnglishCorpus(version,lessons,reading);return cached;
        }
    }
    static String label(String value,String[] keys,String[] names){for(int i=0;i<keys.length;i++)if(keys[i].equals(value))return names[i];return "未知";}
    static String cleanFilter(String value,String[] keys){return Arrays.asList(keys).contains(value)?value:"all";}
    private static String required(JSONObject o,String key)throws JSONException {Object raw=o.get(key);if(!(raw instanceof String)||((String)raw).trim().isEmpty())throw new JSONException("Required text: "+key);return ((String)raw).trim();}
    private static String identifier(JSONObject o,String key)throws JSONException {String s=required(o,key);if(!s.matches("[A-Za-z0-9_-]{1,80}"))throw new JSONException("Invalid stable identifier");return s;}
    private static int integer(JSONObject o,String key)throws JSONException {Object raw=o.get(key);if(!(raw instanceof Number)||((Number)raw).doubleValue()!=((Number)raw).intValue())throw new JSONException("Required integer: "+key);return ((Number)raw).intValue();}
    private static String member(JSONObject o,String key,String[] choices)throws JSONException {String s=required(o,key);for(int i=1;i<choices.length;i++)if(choices[i].equals(s))return s;throw new JSONException("Invalid grammar label: "+key);}
    static final class Lesson {
        final String id,text,translation,order,tense,clause,pattern,explanation;
        Lesson(String id,String text,String translation,String order,String tense,String clause,String pattern,String explanation){this.id=id;this.text=text;this.translation=translation;this.order=order;this.tense=tense;this.clause=clause;this.pattern=pattern;this.explanation=explanation;}
    }
    static final class Passage {
        final String id,title,text,translation;final List<Question> questions;
        Passage(String id,String title,String text,String translation,List<Question> questions){this.id=id;this.title=title;this.text=text;this.translation=translation;this.questions=Collections.unmodifiableList(questions);}
    }
    static final class Question {
        final String id,prompt,evidence,explanation;final List<String> options;final int answerIndex;
        Question(String id,String prompt,List<String> options,int answerIndex,String evidence,String explanation){this.id=id;this.prompt=prompt;this.options=Collections.unmodifiableList(options);this.answerIndex=answerIndex;this.evidence=evidence;this.explanation=explanation;}
    }
}
