package com.ujjwal.music;

import android.app.*;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.animation.LinearInterpolator;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import androidx.media3.common.*;
import androidx.media3.session.*;
import com.google.common.util.concurrent.ListenableFuture;

public class MainActivity extends Activity {
    final int BG=Color.rgb(10,11,19), CARD=Color.rgb(25,27,42), PURPLE=Color.rgb(164,105,255), MUTED=Color.rgb(164,166,184);
    LinearLayout root, content, results;
    TextView miniTitle, miniArtist, playBtn, discCover;
    ObjectAnimator homeDiscSpin;
    ObjectAnimator discSpin;
    EditText searchInput;
    ExecutorService net=Executors.newFixedThreadPool(2);
    ExecutorService artNet=Executors.newFixedThreadPool(4);
    androidx.media3.session.MediaController player;
    ArrayList<JSONObject> tracks=new ArrayList<>();
    ArrayList<JSONObject> favourites=new ArrayList<>();
    int currentIndex=-1;
    String currentPage="Home";
    final String API="https://api.audius.co/v1";
    final String PREF="ujjwal_music";
    Handler handler=new Handler(Looper.getMainLooper());

    SyncManager syncManager;
    boolean applyingSync=false;
    JSONObject pendingSyncMessage;


    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(Color.BLACK);
        loadFavourites();
        syncManager=new SyncManager(this, message -> runOnUiThread(() -> handleSyncMessage(message)));
        SessionToken token=new SessionToken(this,new ComponentName(this,PlaybackService.class));
        ListenableFuture<androidx.media3.session.MediaController> future=new androidx.media3.session.MediaController.Builder(this,token).buildAsync();
        future.addListener(()->{
            try { player=future.get(); player.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean isPlaying){ runOnUiThread(()->updatePlayIcon()); }
                @Override public void onMediaItemTransition(MediaItem item,int reason){
                    runOnUiThread(()->{ syncMiniPlayer(); if(syncManager!=null&&syncManager.isHost()) broadcastSync("play"); });
                }
                @Override public void onPlayerError(PlaybackException error){
                    runOnUiThread(()->toast("Song play error: "+error.getMessage()));
                }
            }); runOnUiThread(()->{ syncMiniPlayer(); if(pendingSyncMessage!=null){ JSONObject m=pendingSyncMessage; pendingSyncMessage=null; handleSyncMessage(m); } }); }
            catch(Exception e){ runOnUiThread(()->toast("Player connect nahi hua")); }
        }, command -> handler.post(command));
        showHome();
    }

    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL); return t;
    }
    GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    LinearLayout vertical(){ LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    LinearLayout horizontal(){ LinearLayout l=new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    void base(String page,String subtitle){
        currentPage=page;
        root=vertical(); root.setBackgroundColor(BG); root.setPadding(dp(18),dp(18),dp(18),dp(7));
        LinearLayout top=horizontal();
        TextView logo=label("♫",30,PURPLE,true); top.addView(logo);
        LinearLayout brand=vertical(); TextView name=label("UJJWAL MUSIC",17,Color.WHITE,true);
        TextView tagline=label("SOUND THAT MOVES YOU",9,MUTED,true); brand.addView(name); brand.addView(tagline);
        LinearLayout.LayoutParams brandP=new LinearLayout.LayoutParams(0,-2,1); brandP.leftMargin=dp(9); top.addView(brand,brandP);
        TextView profile=label("⚙",21,Color.WHITE,true); profile.setGravity(Gravity.CENTER); profile.setBackground(shape(CARD,30)); profile.setPadding(dp(12),dp(8),dp(12),dp(8)); top.addView(profile); profile.setOnClickListener(v->showSettings());
        root.addView(top);
        TextView heading=label(page,28,Color.WHITE,true); LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2); hp.topMargin=dp(22); root.addView(heading,hp);
        TextView sub=label(subtitle,12,MUTED,false); LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(3); sp.bottomMargin=dp(12); root.addView(sub,sp);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(false);
        content=vertical(); scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        buildMiniPlayer();
        buildNavigation();
        setContentView(root);
    }

    void buildMiniPlayer(){
        LinearLayout bar=horizontal(); bar.setPadding(dp(11),dp(9),dp(8),dp(9)); bar.setBackground(shape(Color.rgb(37,29,58),17));
        discCover=label("♫",21,PURPLE,true); discCover.setGravity(Gravity.CENTER); discCover.setBackground(shape(Color.rgb(65,48,91),30)); discCover.setPadding(dp(10),dp(8),dp(10),dp(8)); bar.addView(discCover);
        discSpin=ObjectAnimator.ofFloat(discCover,"rotation",0f,360f); discSpin.setDuration(4200); discSpin.setRepeatCount(ValueAnimator.INFINITE); discSpin.setInterpolator(new LinearInterpolator());
        LinearLayout info=vertical(); miniTitle=label("Choose a song",12,Color.WHITE,true); miniArtist=label("Your music starts here",10,MUTED,false);
        info.addView(miniTitle); info.addView(miniArtist); LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1); ip.leftMargin=dp(10); bar.addView(info,ip);
        TextView prev=label("|◀",18,Color.WHITE,true); bar.addView(prev); prev.setPadding(dp(7),dp(8),dp(7),dp(8)); prev.setOnClickListener(v->previous());
        playBtn=label("▶",22,PURPLE,true); bar.addView(playBtn); playBtn.setPadding(dp(8),dp(6),dp(8),dp(6)); playBtn.setOnClickListener(v->togglePlay());
        TextView next=label("▶|",18,Color.WHITE,true); bar.addView(next); next.setPadding(dp(7),dp(8),dp(7),dp(8)); next.setOnClickListener(v->next());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.topMargin=dp(7); p.bottomMargin=dp(6); root.addView(bar,p);
    }
    void buildNavigation(){
        LinearLayout nav=horizontal(); nav.setGravity(Gravity.CENTER); nav.setPadding(0,dp(5),0,0);
        String[][] items={{"⌂","Home"},{"◈","Explore"},{"⌕","Search"},{"♡","Library"}};
        for(String[] item:items){
            LinearLayout cell=vertical(); cell.setGravity(Gravity.CENTER);
            TextView ico=label(item[0],19,currentPage.equals(item[1])?PURPLE:MUTED,true); TextView txt=label(item[1],10,currentPage.equals(item[1])?PURPLE:MUTED,true);
            cell.addView(ico); cell.addView(txt); nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
            cell.setOnClickListener(v->{ if(item[1].equals("Home"))showHome(); else if(item[1].equals("Explore"))showExplore(); else if(item[1].equals("Search"))showSearch(); else showLibrary(); });
        }
        root.addView(nav);
    }
    void section(String title,String action){
        LinearLayout row=horizontal(); TextView t=label(title,18,Color.WHITE,true); row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null){ TextView more=label(action+"  ›",11,PURPLE,true); row.addView(more); }
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.topMargin=dp(18); p.bottomMargin=dp(9); content.addView(row,p);
    }
    void showHome(){
        base("Discover","Find your next favourite track.");
        LinearLayout hero=vertical(); hero.setPadding(dp(18),dp(19),dp(18),dp(18));
        GradientDrawable gd=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(94,47,150),Color.rgb(39,34,77)}); gd.setCornerRadius(dp(23)); hero.setBackground(gd);
        TextView tag=label("✦  YOUR DAILY SOUNDTRACK",10,Color.rgb(224,205,255),true); hero.addView(tag);
        TextView h=label("Feel every\nbeat.",31,Color.WHITE,true); LinearLayout.LayoutParams hP=new LinearLayout.LayoutParams(-1,-2); hP.topMargin=dp(10); hero.addView(h,hP);
        TextView desc=label("Discover fresh music from independent artists.",12,Color.rgb(226,216,245),false); LinearLayout.LayoutParams dP=new LinearLayout.LayoutParams(-1,-2); dP.topMargin=dp(7); hero.addView(desc,dP);
        TextView explore=label("EXPLORE MUSIC  →",11,Color.WHITE,true); explore.setPadding(dp(13),dp(10),dp(13),dp(10)); explore.setBackground(shape(Color.rgb(121,72,190),18)); LinearLayout.LayoutParams eP=new LinearLayout.LayoutParams(-2,-2); eP.topMargin=dp(15); hero.addView(explore,eP); explore.setOnClickListener(v->showExplore());
        content.addView(hero);
        addHomeDisc();
        TextView party=label("♫  PARTY SYNC  •  Play together on Wi-Fi  →",14,Color.WHITE,true); party.setGravity(Gravity.CENTER); party.setPadding(dp(14),dp(16),dp(14),dp(16)); party.setBackground(shape(Color.rgb(68,43,112),17)); LinearLayout.LayoutParams partyP=new LinearLayout.LayoutParams(-1,-2); partyP.topMargin=dp(12); content.addView(party,partyP); party.setOnClickListener(v->showPartySync());
        section("Trending right now",""); results=vertical(); content.addView(results); loadTracks("/tracks/trending?limit=20",results);
        section("Choose your vibe",null);
        categoryGrid(new String[][]{{"हिंदी","Hindi"},{"Bhojpuri","Bhojpuri"},{"Punjabi","Punjabi"},{"English","English"},{"Chill & Lo-fi","lofi"},{"Devotional","Devotional"}});
    }
    void categoryGrid(String[][] cats){
        for(int i=0;i<cats.length;i+=2){
            LinearLayout row=horizontal();
            for(int j=i;j<Math.min(i+2,cats.length);j++){
                final String q=cats[j][1];
                LinearLayout tile=vertical(); tile.setPadding(dp(14),dp(15),dp(10),dp(15)); tile.setBackground(shape(CARD,16));
                TextView symbol=label("♫",19,PURPLE,true); TextView title=label(cats[j][0],14,Color.WHITE,true); tile.addView(symbol); LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(7); tile.addView(title,tp);
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1); cp.setMargins(0,dp(4),dp(7),dp(4)); row.addView(tile,cp);
                tile.setOnClickListener(v->{ showSearch(); searchInput.setText(q); performSearch(q); });
            }
            content.addView(row);
        }
    }
    void addHomeDisc(){
        LinearLayout panel=horizontal(); panel.setGravity(Gravity.CENTER); panel.setPadding(dp(12),dp(12),dp(12),dp(12)); panel.setBackground(shape(Color.rgb(22,20,37),22));
        LinearLayout copy=vertical(); copy.addView(label("NOW PLAYING VIBES",10,PURPLE,true)); TextView line=label("Feel the beat.",24,Color.WHITE,true); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(8); copy.addView(line,lp); copy.addView(label("Your sound. Your moment.",10,MUTED,false)); panel.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        FrameLayout disc=new FrameLayout(this); disc.setBackground(shape(Color.rgb(5,5,10),100)); panel.addView(disc,new LinearLayout.LayoutParams(dp(138),dp(138)));
        View outer=new View(this); outer.setBackground(shape(Color.rgb(42,42,55),100)); disc.addView(outer,new FrameLayout.LayoutParams(dp(116),dp(116),Gravity.CENTER));
        View inner=new View(this); inner.setBackground(shape(Color.rgb(17,17,27),100)); disc.addView(inner,new FrameLayout.LayoutParams(dp(84),dp(84),Gravity.CENTER));
        TextView hub=label("♫",28,Color.WHITE,true); hub.setGravity(Gravity.CENTER); hub.setBackground(shape(PURPLE,100)); disc.addView(hub,new FrameLayout.LayoutParams(dp(45),dp(45),Gravity.CENTER));
        homeDiscSpin=ObjectAnimator.ofFloat(disc,"rotation",0f,360f); homeDiscSpin.setDuration(8500); homeDiscSpin.setRepeatCount(ValueAnimator.INFINITE); homeDiscSpin.setInterpolator(new LinearInterpolator()); panel.setOnClickListener(v->showSearch()); content.addView(panel);
    }
    void showExplore(){
        base("Explore","Browse genres and discover something new.");
        categoryGrid(new String[][]{{"Hindi","Hindi"},{"Bhojpuri","Bhojpuri"},{"Punjabi","Punjabi"},{"English","English"},{"Electronic","Electronic"},{"Lo-fi","lofi"},{"Hip-Hop","Hip Hop"},{"Devotional","Devotional"}});
        section("Popular tracks",null); results=vertical(); content.addView(results); loadTracks("/tracks/trending?limit=20",results);
    }
    void showSearch(){
        base("Search","Search by song title, artist or mood.");
        LinearLayout search=horizontal(); search.setPadding(dp(12),dp(5),dp(5),dp(5)); search.setBackground(shape(CARD,15));
        searchInput=new EditText(this); searchInput.setSingleLine(true); searchInput.setTextColor(Color.WHITE); searchInput.setHintTextColor(MUTED);
        searchInput.setHint("What do you want to play?"); searchInput.setTextSize(14); searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH); searchInput.setBackgroundColor(Color.TRANSPARENT);
        search.addView(searchInput,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView go=label("⌕",24,PURPLE,true); go.setGravity(Gravity.CENTER); go.setPadding(dp(12),0,dp(12),0); search.addView(go); content.addView(search);
        go.setOnClickListener(v->performSearch(searchInput.getText().toString().trim()));
        searchInput.setOnEditorActionListener((v,a,e)->{ if(a==EditorInfo.IME_ACTION_SEARCH){performSearch(searchInput.getText().toString().trim()); return true;} return false;});
        LinearLayout filters=horizontal(); filters.setPadding(0,dp(10),0,dp(8));
        String[][] chips={{"All",""},{"Hindi","Hindi"},{"Bhojpuri","Bhojpuri"},{"Punjabi","Punjabi"},{"English","English"},{"Lo-fi","lofi"}};
        for(String[] chip:chips){ TextView c=label(chip[0],11,Color.WHITE,true); c.setGravity(Gravity.CENTER); c.setPadding(dp(13),dp(9),dp(13),dp(9)); c.setBackground(shape(CARD,22)); LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,-2); cp.rightMargin=dp(6); filters.addView(c,cp); c.setOnClickListener(v->{searchInput.setText(chip[1]); if(chip[1].isEmpty()){results.removeAllViews();}else performSearch(chip[1]);}); }
        HorizontalScrollView chipScroll=new HorizontalScrollView(this); chipScroll.setHorizontalScrollBarEnabled(false); chipScroll.addView(filters); content.addView(chipScroll);
        section("Search results",null); results=vertical(); content.addView(results);
    }
    void performSearch(String q){
        if(q==null||q.trim().isEmpty()){toast("Song ya artist ka naam likhiye");return;}
        if(results==null||!results.isShown()){ if(!currentPage.equals("Search"))showSearch(); }
        results.removeAllViews(); TextView loading=label("Searching for “"+q+"” ...",13,MUTED,false); results.addView(loading);
        try{ loadTracks("/tracks/search?query="+URLEncoder.encode(q,"UTF-8")+"&limit=20",results); }
        catch(Exception e){toast("Search nahi ho paya");}
    }
    void showLibrary(){
        base("Your Library","Your saved music, all in one place.");
        section("♥  Favourite tracks",null); results=vertical(); content.addView(results);
        if(favourites.isEmpty()){ TextView empty=label("No favourites yet.\nTap the ♡ beside any track to save it here.",13,MUTED,false); empty.setPadding(dp(12),dp(20),dp(12),dp(20)); results.addView(empty); }
        else renderTracks(favourites,results);
    }
    void loadTracks(String path,LinearLayout target){
        net.execute(()->{
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection(); c.setConnectTimeout(6000); c.setReadTimeout(9000); c.setRequestProperty("Accept","application/json"); c.setRequestProperty("User-Agent","UjjwalMusic/2.1");
                BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream())); StringBuilder out=new StringBuilder(); String line;
                while((line=r.readLine())!=null)out.append(line); r.close(); c.disconnect();
                JSONArray data=new JSONObject(out.toString()).optJSONArray("data"); ArrayList<JSONObject> found=new ArrayList<>();
                if(data!=null)for(int i=0;i<data.length();i++)found.add(data.getJSONObject(i));
                runOnUiThread(()->{ target.removeAllViews(); if(found.isEmpty()){target.addView(label("No tracks found. Try another search.",12,MUTED,false));return;} if(path.contains("/search"))tracks.clear(); tracks.clear(); tracks.addAll(found); renderTracks(found,target); });
            }catch(Exception e){runOnUiThread(()->{target.removeAllViews();target.addView(label("Could not load music. Check internet and try again.",12,MUTED,false));});}
        });
    }
    void renderTracks(ArrayList<JSONObject> list,LinearLayout target){
        for(int i=0;i<list.size();i++){
            JSONObject track=list.get(i); String title=track.optString("title","Unknown track");
            JSONObject u=track.optJSONObject("user"); String artist=u==null?"Unknown artist":u.optString("name","Unknown artist");
            String id=track.optString("id","");
            LinearLayout row=horizontal(); row.setPadding(dp(9),dp(9),dp(8),dp(9)); row.setBackground(shape(CARD,14));
            ImageView art=new ImageView(this); art.setScaleType(ImageView.ScaleType.CENTER_CROP); art.setBackground(shape(Color.rgb(48,39,68),11)); art.setClipToOutline(true); art.setImageResource(android.R.drawable.ic_media_play); row.addView(art,new LinearLayout.LayoutParams(dp(54),dp(54)));
            JSONObject artwork=track.optJSONObject("artwork"); String artUrl=artwork==null?"":artwork.optString("150x150",artwork.optString("480x480","")); if(!artUrl.isEmpty())loadArtwork(artUrl,art);
            LinearLayout info=vertical(); TextView name=label(title,13,Color.WHITE,true); name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView by=label(artist,10,MUTED,false); by.setMaxLines(1); info.addView(name); info.addView(by);
            LinearLayout.LayoutParams infop=new LinearLayout.LayoutParams(0,-2,1); infop.leftMargin=dp(10); row.addView(info,infop);
            TextView fav=label(isFav(id)?"♥":"♡",23,isFav(id)?PURPLE:MUTED,true); row.addView(fav); fav.setPadding(dp(7),dp(5),dp(7),dp(5));
            TextView play=label("▶",17,PURPLE,true); row.addView(play); play.setPadding(dp(7),dp(5),dp(5),dp(5));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.setMargins(0,dp(3),0,dp(3)); target.addView(row,rp);
            final int index=i; row.setOnClickListener(v->startQueue(list,index));
            play.setOnClickListener(v->startQueue(list,index));
            fav.setOnClickListener(v->{toggleFavourite(track); fav.setText(isFav(id)?"♥":"♡"); fav.setTextColor(isFav(id)?PURPLE:MUTED);});
        }
    }
    void showPartySync(){
        base("Party Sync","Same Wi-Fi par phones ko music ke saath connect karein.");
        TextView info=label("Sabhi phones mein Ujjwal Music khula rakhein aur ek hi Wi-Fi se connect karein.",13,MUTED,false);
        info.setPadding(dp(4),dp(8),dp(4),dp(16)); content.addView(info);
        TextView create=label("＋  CREATE PARTY",15,Color.WHITE,true); create.setGravity(Gravity.CENTER);
        create.setPadding(dp(14),dp(17),dp(14),dp(17)); create.setBackground(shape(Color.rgb(89,55,145),16));
        content.addView(create); create.setOnClickListener(v->{
            boolean ok=syncManager.startHost();
            toast(ok?"Party created. Ab doosre phone par Join karein.":"Party start nahi hui. Wi-Fi check karein.");
        });
        section("NEARBY PHONES",null);
        TextView scanStatus=label("Nearby parties dhoondh rahe hain...",12,MUTED,false); content.addView(scanStatus);
        LinearLayout nearby=vertical(); content.addView(nearby);
        syncManager.startDiscovery(new SyncManager.PartyListener(){
            @Override public void onPartyFound(String name,String address){
                runOnUiThread(()->{
                    for(int i=0;i<nearby.getChildCount();i++) if(address.equals(nearby.getChildAt(i).getTag())) return;
                    scanStatus.setText("Available phones — Join par tap karein");
                    TextView item=label("📱  "+name+"     JOIN  →",14,Color.WHITE,true);
                    item.setPadding(dp(14),dp(16),dp(14),dp(16)); item.setBackground(shape(CARD,14));
                    item.setTag(address); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,dp(5),0,dp(5)); nearby.addView(item,p);
                    item.setOnClickListener(view->syncManager.join(address,connected->runOnUiThread(()->toast(connected?"Party se connect ho gaya":"Connect nahi hua. Same Wi-Fi check karein"))));
                });
            }
            @Override public void onPartyLost(String address){
                runOnUiThread(()->{for(int i=nearby.getChildCount()-1;i>=0;i--)if(address.equals(nearby.getChildAt(i).getTag()))nearby.removeViewAt(i);if(nearby.getChildCount()==0)scanStatus.setText("Koi party nahi mili. Doosre phone par Create Party dabayein.");});
            }
        });
        TextView leave=label("DISCONNECT",12,MUTED,true); leave.setGravity(Gravity.CENTER); leave.setPadding(dp(12),dp(16),dp(12),dp(16)); content.addView(leave);
        leave.setOnClickListener(v->{syncManager.stop();toast("Party disconnected");});
    }
    void handleSyncMessage(JSONObject m){
        if(syncManager==null||syncManager.isHost())return;
        if(player==null){ pendingSyncMessage=m; return; }
        String action=m.optString("action");
        if("play".equals(action)){String id=m.optString("id"); if(id.isEmpty())return; playSyncedTrack(id,m.optLong("position",0),m.optBoolean("playing",true));}
        else if("pause".equals(action)&&player!=null){player.pause();}
        else if("resume".equals(action)&&player!=null){player.play();}
        else if("seek".equals(action)&&player!=null){player.seekTo(m.optLong("position",0));}
    }
    void playSyncedTrack(String id,long position,boolean playing){
        if(player==null)return;
        MediaMetadata md=new MediaMetadata.Builder().setTitle("Party Sync").setArtist("Ujjwal Music").build();
        MediaItem item=new MediaItem.Builder().setUri(Uri.parse(API+"/tracks/"+id+"/stream")).setMediaMetadata(md).build();
        player.setMediaItem(item,position); player.prepare(); if(playing)player.play(); syncMiniPlayer();
    }
    void broadcastSync(String action){
        if(syncManager==null||!syncManager.isHost()||player==null)return;
        try{JSONObject m=new JSONObject();m.put("action",action);m.put("position",player.getCurrentPosition());m.put("playing",player.isPlaying()); if(player.getCurrentMediaItem()!=null)m.put("id",player.getCurrentMediaItem().localConfiguration.uri.toString().replace(API+"/tracks/","").replace("/stream","")); syncManager.send(m);}catch(Exception ignored){}
    }
    void showSettings(){
        base("Settings","Make Ujjwal Music yours.");
        section("Playback",null);
        settingRow("Background playback","Music keeps playing outside the app","✓");
        settingRow("Your library","Manage your favourite tracks","♡");
        settingRow("Music catalogue","Independent music powered by Audius","♫");
        settingRow("About Ujjwal Music","Version 2.0","ⓘ");
    }
    void settingRow(String title,String desc,String iconText){
        LinearLayout row=horizontal(); row.setPadding(dp(12),dp(14),dp(12),dp(14)); row.setBackground(shape(CARD,15));
        TextView ic=label(iconText,19,PURPLE,true); row.addView(ic); LinearLayout info=vertical(); info.addView(label(title,13,Color.WHITE,true)); info.addView(label(desc,10,MUTED,false)); LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1); ip.leftMargin=dp(12); row.addView(info,ip); row.addView(label("›",22,MUTED,true)); LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.setMargins(0,dp(4),0,dp(4)); content.addView(row,rp);
        row.setOnClickListener(v->{if(title.equals("Your library"))showLibrary();else toast(desc);});
    }
    void loadArtwork(String url,ImageView view){
        artNet.execute(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(4000);c.setReadTimeout(5000);Bitmap b=BitmapFactory.decodeStream(c.getInputStream());c.disconnect();if(b!=null)runOnUiThread(()->view.setImageBitmap(b));}catch(Exception ignored){}});
    }
    void startQueue(ArrayList<JSONObject> list,int index){
        if(player==null){toast("Player connect ho raha hai, dobara try karein");return;}
        try{
            ArrayList<MediaItem> items=new ArrayList<>();
            for(JSONObject t:list){
                String title=t.optString("title","Unknown"); JSONObject u=t.optJSONObject("user");
                String artist=u==null?"Unknown":u.optString("name","Unknown");
                MediaMetadata md=new MediaMetadata.Builder().setTitle(title).setArtist(artist).build();
                items.add(new MediaItem.Builder().setUri(Uri.parse(API+"/tracks/"+t.optString("id")+"/stream")).setMediaMetadata(md).build());
            }
            tracks.clear(); tracks.addAll(list); currentIndex=index;
            player.setMediaItems(items,index,0); player.prepare(); player.play(); syncMiniPlayer(); broadcastSync("play");
        }catch(Exception e){toast("Ye track play nahi ho paya");}
    }
    void togglePlay(){ if(player==null){toast("Pehle koi song play karein");return;} if(player.isPlaying()){player.pause();broadcastSync("pause");} else {player.play();broadcastSync("resume");} updatePlayIcon(); }
    void next(){ if(player!=null&&player.hasNextMediaItem()){player.seekToNextMediaItem();broadcastSync("play");} else toast("Queue mein agla song nahi hai"); }
    void previous(){ if(player!=null&&player.hasPreviousMediaItem()){player.seekToPreviousMediaItem();broadcastSync("play");} else if(player!=null&&player.getCurrentPosition()>3000){player.seekTo(0);broadcastSync("seek");} else toast("Pichhla song nahi hai"); }
    void syncMiniPlayer(){
        if(player!=null&&player.getCurrentMediaItem()!=null){
            MediaMetadata m=player.getMediaMetadata(); miniTitle.setText(m.title==null?"Now playing":m.title.toString());
            miniArtist.setText(m.artist==null?"Ujjwal Music":m.artist.toString());
        } updatePlayIcon();
    }
    void updatePlayIcon(){
        boolean playing=player!=null&&player.isPlaying();
        if(playBtn!=null)playBtn.setText(playing?"Ⅱ":"▶");
        if(homeDiscSpin!=null){if(playing){if(!homeDiscSpin.isStarted())homeDiscSpin.start();}else if(homeDiscSpin.isStarted())homeDiscSpin.cancel();}
        if(discSpin!=null){ if(playing){ if(!discSpin.isStarted())discSpin.start(); } else if(discSpin.isStarted()){ discSpin.cancel(); discCover.setRotation(0f); } }
    }
    boolean isFav(String id){ for(JSONObject t:favourites)if(t.optString("id").equals(id))return true; return false; }
    void toggleFavourite(JSONObject t){
        String id=t.optString("id");
        if(isFav(id)){ for(int i=favourites.size()-1;i>=0;i--)if(favourites.get(i).optString("id").equals(id))favourites.remove(i); toast("Favourite se hata diya"); }
        else{ favourites.add(t); toast("Favourite mein save ho gaya ♥"); }
        saveFavourites();
    }
    void loadFavourites(){
        try{ JSONArray a=new JSONArray(getSharedPreferences(PREF,0).getString("favourites","[]")); for(int i=0;i<a.length();i++)favourites.add(a.getJSONObject(i)); }catch(Exception ignored){}
    }
    void saveFavourites(){
        JSONArray a=new JSONArray(); for(JSONObject t:favourites)a.put(t);
        getSharedPreferences(PREF,0).edit().putString("favourites",a.toString()).apply();
    }
    @Override public void onBackPressed(){ if(!currentPage.equals("Home"))showHome(); else super.onBackPressed(); }
    @Override protected void onDestroy(){ super.onDestroy(); net.shutdownNow(); artNet.shutdownNow(); if(player!=null)player.release(); if(syncManager!=null)syncManager.stop(); }
}