
package com.ujjwal.music;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

public class MainActivity extends Activity {

    LinearLayout root, content;
    int purple = Color.rgb(160,90,255);
    int white = Color.WHITE;

    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(12,12,20));
        getWindow().setNavigationBarColor(Color.BLACK);
        showHome();
    }

    TextView text(String s,int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(white);
        t.setTypeface(null,Typeface.BOLD);
        return t;
    }

    GradientDrawable bg(int color,int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    void base(String title) {
        root = new LinearLayout(this);
        root.setOrientation(1);
        root.setPadding(20,20,20,10);
        root.setBackgroundColor(Color.rgb(12,12,20));

        TextView heading=text("♫ UJJWAL MUSIC",23);
        heading.setTextColor(purple);
        root.addView(heading);

        TextView page=text(title,27);
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1,-2);
        p.setMargins(0,25,0,15);
        root.addView(page,p);

        ScrollView scroll=new ScrollView(this);
        content=new LinearLayout(this);
        content.setOrientation(1);
        scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout nav=new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        String[] names={"⌂ Home","◉ Explore","⌕ Search","♡ Library"};

        for(String n:names) {
            TextView item=text(n,12);
            item.setGravity(Gravity.CENTER);
            item.setPadding(7,15,7,15);
            nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
            item.setOnClickListener(v->{
                if(n.contains("Home")) showHome();
                else if(n.contains("Explore")) showExplore();
                else if(n.contains("Search")) showSearch();
                else showLibrary();
            });
        }
        root.addView(nav);
        setContentView(root);
    }

    void section(String title) {
        TextView t=text(title,20);
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1,-2);
        p.setMargins(0,20,0,12);
        content.addView(t,p);
    }

    void showHome() {
        base("Discover Music");

        TextView banner=text("YOUR MUSIC.\nYOUR VIBE.\n\nDiscover something beautiful.",23);
        banner.setPadding(20,30,20,30);
        banner.setBackground(bg(Color.rgb(75,35,125),25));
        content.addView(banner);

        section("🔥 Trending Music");
        song("Today's Top Hits","Popular music");
        song("Bollywood Hits","Hindi collection");
        song("Bhojpuri Beats","Regional collection");

        section("🎧 Browse Categories");
        song("Hindi Music","Explore Hindi songs");
        song("English Music","Explore English songs");
        song("Punjabi Music","Explore Punjabi songs");
        song("Devotional","Peaceful music");
    }

    void song(String name,String sub) {
        TextView t=text("♫   "+name+"\n      "+sub+"       ▶",16);
        t.setPadding(15,18,10,18);
        t.setBackground(bg(Color.rgb(30,29,43),18));
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1,-2);
        p.setMargins(0,5,0,5);
        content.addView(t,p);
        t.setOnClickListener(v->{
            Toast.makeText(this,
                "Music catalogue will be connected next!",
                Toast.LENGTH_SHORT).show();
        });
    }

    void showExplore() {
        base("Explore");
        section("Music Categories");
        song("Bollywood","Hindi film songs");
        song("Bhojpuri","Regional hits");
        song("Punjabi","Punjabi songs");
        song("English","International music");
        song("Devotional","Spiritual music");
    }

    void showSearch() {
        base("Search Music");
        EditText input=new EditText(this);
        input.setHint("Search songs or artists...");
        input.setSingleLine(true);
        input.setTextColor(white);
        input.setHintTextColor(Color.GRAY);
        content.addView(input);
        section("Find your favourite music");
        song("Popular Artists","Discover artists");
    }

    void showLibrary() {
        base("My Library");
        section("Your Collection");
        song("♡ Favourite Songs","Your liked music");
        song("Recently Played","Listening history");
        song("My Playlists","Your playlists");
    }
}

