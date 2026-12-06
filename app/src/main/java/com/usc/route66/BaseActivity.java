package com.usc.route66;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Shared base activity providing bottom navigation bar wiring and active-tab styling
 * across MapActivity, SearchActivity, NotificationActivity, and ChatbotActivity.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected static final String NAV_MAP = "map";
    protected static final String NAV_SEARCH = "search";
    protected static final String NAV_NEWS = "news";
    protected static final String NAV_CHATBOT = "chatbot";

    private String activeNavPage = "";

    protected void setupBottomNav(String activePage) {
        this.activeNavPage = activePage;
        setActiveBottomNav(activePage);

        View navMap = findViewById(R.id.navMap);
        View navSearch = findViewById(R.id.navSearch);
        View navNews = findViewById(R.id.navNews);
        View navChatbot = findViewById(R.id.navChatbot);

        if (navMap != null) navMap.setOnClickListener(this::openMapPage);
        if (navSearch != null) navSearch.setOnClickListener(this::openSearchPage);
        if (navNews != null) navNews.setOnClickListener(this::openNotifPage);
        if (navChatbot != null) navChatbot.setOnClickListener(this::openChatbotPage);
    }

    protected void setActiveBottomNav(String activePage) {
        this.activeNavPage = activePage;
        setNavItem(R.id.iconMap, R.id.textMap, NAV_MAP.equals(activePage));
        setNavItem(R.id.iconSearch, R.id.textSearch, NAV_SEARCH.equals(activePage));
        setNavItem(R.id.iconNews, R.id.textNews, NAV_NEWS.equals(activePage));
        setNavItem(R.id.iconChatbot, R.id.textChatbot, NAV_CHATBOT.equals(activePage));
    }

    private void setNavItem(int iconId, int textId, boolean selected) {
        ImageView icon = findViewById(iconId);
        TextView text = findViewById(textId);
        int color = selected ? Color.parseColor("#1E40AF") : Color.parseColor("#8A8A8A");
        if (icon != null) icon.setColorFilter(color);
        if (text != null) {
            text.setTextColor(color);
            text.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    public void openMapPage(View view) {
        if (!NAV_MAP.equals(activeNavPage)) {
            startActivity(new Intent(this, MapActivity.class));
        }
    }

    public void openSearchPage(View view) {
        if (!NAV_SEARCH.equals(activeNavPage)) {
            startActivity(new Intent(this, SearchActivity.class));
        }
    }

    public void openNotifPage(View view) {
        if (!NAV_NEWS.equals(activeNavPage)) {
            startActivity(new Intent(this, NotificationActivity.class));
        }
    }

    public void openChatbotPage(View view) {
        if (!NAV_CHATBOT.equals(activeNavPage)) {
            startActivity(new Intent(this, ChatbotActivity.class));
        }
    }

    /** Utility to resolve a station brand logo drawable without reflection. */
    public static int resolveLogoRes(String companyOrName) {
        if (companyOrName == null) return R.drawable.gaspump_logo;
        String lower = companyOrName.toLowerCase().trim();
        if (lower.contains("shell")) return R.drawable.shell_logo;
        if (lower.contains("petron")) return R.drawable.petron_logo;
        if (lower.contains("caltex")) return R.drawable.caltex_logo;
        if (lower.contains("phoenix")) return R.drawable.phoenix_logo;
        if (lower.contains("seaoil")) return R.drawable.seaoil_logo;
        return R.drawable.gaspump_logo;
    }
}
