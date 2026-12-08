package cn.dayline.app;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.widget.Toast;
import java.util.Set;

/** Uses an installed English voice that explicitly declares no network requirement. */
final class OfflineSpeech {
    private final Context context;private final Handler main=new Handler(Looper.getMainLooper());
    private TextToSpeech engine;private boolean ready,closed,initializing,loop,slow;private String text="";private int generation;
    OfflineSpeech(Context context){this.context=context.getApplicationContext();}
    void speak(String value,boolean slow,boolean loop){
        if(closed)return;this.text=value;this.slow=slow;this.loop=loop;generation++;
        if(ready){play(generation);return;}if(initializing)return;initializing=true;
        engine=new TextToSpeech(context,status->main.post(()->initialize(status)));
    }
    private void initialize(int status){
        if(closed){if(engine!=null)engine.shutdown();return;}initializing=false;
        if(status!=TextToSpeech.SUCCESS){unavailable();return;}
        try{Set<Voice> voices=engine.getVoices();Voice chosen=null;
            if(voices!=null)for(Voice voice:voices){Set<String> features=voice.getFeatures();
                if("en".equals(voice.getLocale().getLanguage())&&!voice.isNetworkConnectionRequired()&&(features==null||!features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))){
                    if(chosen==null||score(voice)>score(chosen))chosen=voice;}}
            if(chosen==null||engine.setVoice(chosen)!=TextToSpeech.SUCCESS){unavailable();return;}
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                @Override public void onStart(String id){}
                @Override public void onDone(String id){main.post(()->{if(!closed&&loop&&id.equals(String.valueOf(generation)))main.postDelayed(()->playIfCurrent(id),350);});}
                @Override public void onError(String id){main.post(()->{if(!closed&&id.equals(String.valueOf(generation))){loop=false;Toast.makeText(context,"朗读失败，请检查系统离线语音包",Toast.LENGTH_SHORT).show();}});}
            });ready=true;play(generation);
        }catch(Exception e){unavailable();}
    }
    private int score(Voice voice){return voice.getQuality()+("US".equals(voice.getLocale().getCountry())?1000:0);}
    private void playIfCurrent(String id){if(!closed&&loop&&id.equals(String.valueOf(generation)))play(generation);}
    private void play(int ticket){if(closed||!ready||ticket!=generation||text.isEmpty())return;engine.setSpeechRate(slow?.7f:1f);Bundle options=new Bundle();options.putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS,"true");if(engine.speak(text,TextToSpeech.QUEUE_FLUSH,options,String.valueOf(ticket))==TextToSpeech.ERROR)unavailable();}
    private void unavailable(){ready=false;initializing=false;loop=false;if(engine!=null){engine.shutdown();engine=null;}Toast.makeText(context,"未找到可用的离线英语语音，请先在系统语音设置中安装英语语音包",Toast.LENGTH_LONG).show();}
    void stop(){generation++;loop=false;text="";if(engine!=null)engine.stop();}
    void close(){closed=true;stop();main.removeCallbacksAndMessages(null);if(engine!=null){engine.shutdown();engine=null;}}
}
