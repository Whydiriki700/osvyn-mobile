package id.riki.osvyn.mobile;

import android.os.Bundle;

/**
 * Konektor tab (1.8.0): the connector directory as real entries
 * with a clear status, per the parity rule that nothing from the
 * Hub may silently go missing on Mobile. Every service carries
 * its own status; management lives in the Hub in this wave and
 * the full connector surface arrives on Mobile with the
 * connector wave. The Google Workspace family is listed one
 * service per entry, the same twenty the Hub shows (GW_LAYANAN).
 */
public class KonektorActivity extends TabDasar {

    private static final String[][] LAYANAN = {
            {"Gmail", "Google"},
            {"Google Calendar", "Google"},
            {"Google Kontak", "Google"},
            {"Google Docs", "Google"},
            {"Google Drive", "Google"},
            {"Google Sheets", "Google"},
            {"Facebook", "Meta"},
            {"Instagram DM", "Meta"},
            {"Threads DM", "Meta"},
            {"GitHub", "Dev"},
            {"Gumroad", "Jualan"},
            {"Vercel", "Dev"},
    };

    private static final String[] WORKSPACE = {
            "Gmail", "Calendar", "Drive", "Docs", "Sheets", "Slides",
            "Meet", "Chat", "Contacts", "Tasks", "Keep", "Forms",
            "Sites", "Admin Console", "Gemini untuk Workspace", "Vault",
            "YouTube", "Photos", "Business Profile", "Maps",
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.KONEKTOR, "Konektor");
        for (String[] l : LAYANAN) {
            isi.addView(barisMenu(l[0] + " · " + l[1], "Di Hub", null));
        }
        isi.addView(kepalaGrup("GOOGLE WORKSPACE"));
        for (String w : WORKSPACE) {
            isi.addView(barisMenu("Google " + w, "Di Hub", null));
        }
    }
}
