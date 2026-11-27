package com.ujjwal.music;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.ComponentName;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;

public class MainActivity extends Activity {
    LinearLayout root, content;
    int purple=Color.rgb(160,90,255), white=Color.WHITE;
    ExecutorService net=Executors.newSingleThreadExecutor();
    MediaController controller;
    ListView listView;
    TextView nowTitle, playButton;
    java.util.ArrayList<JSONObject> tracks=new java.util.ArrayList<>();
    static final String API="https://api.audius.co/v1";

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(12,12,20));
        getWindow().setNavigationBarColor(Color.BLACK);
        SessionToken token=new SessionToken(this,new ComponentName(this,PlaybackService.class));
        ListenableFuture<MediaController> future=new MediaController.Builder(this,token).buildAsync();
        future.addListener(()->{
            try { controller=future.get(); }
            catch(Exception e){ runOnUiThread(()->toast("Player connect nahi hua")); }
        }, command -> new Handler(Looper.getMainLooper()).post(command));
        showHome();
    }

    TextView text(String s,int size){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size);
        t.setTextColor(white); t.setTypeface(null,Typeface.BOLD); return t;
    }
    GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d;
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    void base(String title){
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(18,18,18,8);
        root.setBackgroundColor(Color.rgb(12,12,20));
        TextView brand=text("♫ UJJWAL MUSIC",22); brand.setTextColor(purple); root.addView(brand);
        TextView page=text(title,26); LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,-2);
        pp.setMargins(0,18,0,12); root.addView(page,pp);
        ScrollView scroll=new ScrollView(this); content=new LinearLayout(this); content.setOrientation(1);
        scroll.addView(content); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout playerBar=new LinearLayout(this); playerBar.setGravity(Gravity.CENTER_VERTICAL);
        playerBar.setPadding(10,8,10,8); playerBar.setBackground(bg(Color.rgb(38,32,55),16));
        nowTitle=text("Choose a song to play",13); playerBar.addView(nowTitle,new LinearLayout.LayoutParams(0,-2,1));
        playButton=text("▶",22); playButton.setTextColor(purple); playerBar.addView(playButton);
        playButton.setOnClickListener(v->{ if(controller!=null){ if(controller.isPlaying()) controller.pause(); else controller.play(); }});
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2); bp.setMargins(0,6,0,6); root.addView(playerBar,bp);
        LinearLayout nav=new LinearLayout(this); nav.setGravity(Gravity.CENTER);
        String[] names={"⌂ Home","◉ Explore","⌕ Search","♡ Library"};
        for(String n:names){ TextView item=text(n,12); item.setGravity(Gravity.CENTER); item.setPadding(4,13,4,13);
            nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
            item.setOnClickListener(v->{ if(n.contains("Home"))showHome(); else if(n.contains("Explore"))showExplore(); else if(n.contains("Search"))showSearch(); else showLibrary(); });
        }
        root.addView(nav); setContentView(root);
    }
    void section(String s){ TextView t=text(s,19); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,18,0,10); content.addView(t,p); }
    void showHome(){
        base("Discover Music");
        TextView banner=text("YOUR MUSIC.\nYOUR VIBE.\n\nDiscover independent music from around the world.",22);
        banner.setPadding(18,25,18,25); banner.setBackground(bg(Color.rgb(75,35,125),24)); content.addView(banner);
        section("🔥 Trending Music"); loadTracks("/tracks/trending?limit=20", "Loading trending music...");
        section("🎧 Browse Categories");
        category("Hindi Music","Hindi"); category("Bhojpuri Beats","Bhojpuri"); category("Punjabi Music","Punjabi");
        category("English Music","English"); category("Devotional","Devotional");
    }
    void category(String title,String query){
        TextView t=text("♫  "+title+"     ›",16); t.setPadding(15,16,10,16); t.setBackground(bg(Color.rgb(30,29,43),16));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,4,0,4); content.addView(t,p);
        t.setOnClickListener(v->searchTracks(query));
    }
    void showExplore(){
        base("Explore"); section("Discover music by category");
        category("Bollywood / Hindi","Hindi Bollywood"); category("Bhojpuri","Bhojpuri");
        category("Punjabi","Punjabi"); category("English","English"); category("Devotional","Devotional");
        section("Popular right now"); loadTracks("/tracks/trending?limit=20","Loading...");
    }
    void showSearch(){
        base("Search Music");
        EditText input=new EditText(this); input.setSingleLine(true); input.setTextColor(white);
        input.setHintTextColor(Color.GRAY); input.setHint("Search songs, artists..."); input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setPadding(14,10,14,10); input.setBackground(bg(Color.rgb(35,34,48),14)); content.addView(input);
        Button go=new Button(this); go.setText("SEARCH"); content.addView(go);
        Runnable search=()->{ String q=input.getText().toString().trim(); if(!q.isEmpty()) searchTracks(q); };
        go.setOnClickListener(v->search.run()); input.setOnEditorActionListener((v,a,e)->{ if(a==EditorInfo.IME_ACTION_SEARCH){search.run(); return true;} return false;});
        section("Search results");
    }
    void showLibrary(){ base("My Library"); section("Your Collection");
        TextView info=text("Your favourites and playlists will appear here as you save tracks.",14); content.addView(info);
    }
    void searchTracks(String q){
        try { loadTracks("/tracks/search?query="+URLEncoder.encode(q,"UTF-8")+"&limit=25","Searching "+q+"..."); }
        catch(Exception e){ toast("Search error"); }
    }
    void loadTracks(String path,String loading){
        section(loading);
        net.execute(()->{
            try{
                URL url=new URL(API+path); HttpURLConnection c=(HttpURLConnection)url.openConnection();
                c.setRequestMethod("GET"); c.setConnectTimeout(15000); c.setReadTimeout(20000);
                c.setRequestProperty("Accept","application/json");
                BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder out=new StringBuilder(); String line; while((line=r.readLine())!=null)out.append(line); r.close(); c.disconnect();
                JSONArray data=new JSONObject(out.toString()).optJSONArray("data");
                java.util.ArrayList<JSONObject> found=new java.util.ArrayList<>();
                if(data!=null)for(int i=0;i<data.length();i++) found.add(data.getJSONObject(i));
                runOnUiThread(()->showTrackResults(found));
            }catch(Exception e){ runOnUiThread(()->toast("Music list load nahi hui. Internet/API dobara try karein.")); }
        });
    }
    void showTrackResults(java.util.ArrayList<JSONObject> found){
        tracks.clear(); tracks.addAll(found);
        if(found.isEmpty()){ toast("Is search mein tracks nahi mile"); return; }
        section("♫ "+found.size()+" tracks found");
        for(JSONObject track:found){
            String title=track.optString("title","Unknown track");
            JSONObject user=track.optJSONObject("user");
            String artist=user==null?"Unknown artist":user.optString("name","Unknown artist");
            TextView row=text("♫  "+title+"\n     "+artist+"     ▶",15);
            row.setPadding(14,15,10,15); row.setBackground(bg(Color.rgb(30,29,43),15));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,4,0,4); content.addView(row,p);
            row.setOnClickListener(v->playTrack(track,title,artist));
        }
    }
    void playTrack(JSONObject track,String title,String artist){
        if(controller==null){ toast("Player abhi connect ho raha hai"); return; }
        String id=track.optString("id","");
        if(id.isEmpty()){ toast("Track ID nahi mila"); return; }
        String stream=API+"/tracks/"+id+"/stream";
        MediaMetadata metadata=new MediaMetadata.Builder().setTitle(title).setArtist(artist).build();
        MediaItem item=new MediaItem.Builder().setUri(Uri.parse(stream)).setMediaMetadata(metadata).build();
        controller.setMediaItem(item); controller.prepare(); controller.play();
        if(nowTitle!=null)nowTitle.setText(title+" • "+artist);
        if(playButton!=null)playButton.setText("Ⅱ");
        toast("Now playing: "+title);
    }
    @Override protected void onDestroy(){
        super.onDestroy(); net.shutdownNow();
        if(controller!=null)controller.release();
    }
}