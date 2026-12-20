package id.riki.osvyn.mobile;

import android.content.Context;

import java.util.Locale;
import java.util.TimeZone;

/** Timezone per profil 1.9.8. Bawaan dari negara config WireGuard
 *  yang dipilih untuk profil, bisa diubah pengguna, tersimpan.
 *  Jam sistem ponsel tidak diubah. */
final class ZonaProfil {
    private ZonaProfil() {}

    static final String[] ZONA = {
            "Asia/Jakarta", "Asia/Singapore", "Asia/Ho_Chi_Minh", "Asia/Bangkok",
            "Asia/Kuala_Lumpur", "Asia/Manila", "Asia/Shanghai", "Asia/Taipei",
            "Asia/Tokyo", "Asia/Seoul", "Asia/Kolkata", "Asia/Dhaka",
            "Asia/Yangon", "Asia/Phnom_Penh", "Australia/Sydney", "Australia/Perth",
            "Pacific/Auckland", "Europe/London", "Europe/Paris", "Europe/Berlin",
            "America/New_York", "America/Chicago", "America/Denver",
            "America/Los_Angeles", "America/Toronto", "America/Sao_Paulo",
            "America/Mexico_City", "Asia/Dubai", "Asia/Hong_Kong", "UTC"};

    private static String zonaNegara(String kode) {
        switch (kode) {
            case "ID": return "Asia/Jakarta";
            case "SG": return "Asia/Singapore";
            case "VN": return "Asia/Ho_Chi_Minh";
            case "TH": return "Asia/Bangkok";
            case "MY": return "Asia/Kuala_Lumpur";
            case "PH": return "Asia/Manila";
            case "CN": return "Asia/Shanghai";
            case "TW": return "Asia/Taipei";
            case "JP": return "Asia/Tokyo";
            case "KR": return "Asia/Seoul";
            case "IN": return "Asia/Kolkata";
            case "BD": return "Asia/Dhaka";
            case "MM": return "Asia/Yangon";
            case "KH": return "Asia/Phnom_Penh";
            case "AU": return "Australia/Sydney";
            case "NZ": return "Pacific/Auckland";
            case "GB": return "Europe/London";
            case "FR": return "Europe/Paris";
            case "DE": return "Europe/Berlin";
            case "US": return "America/New_York";
            case "CA": return "America/Toronto";
            case "BR": return "America/Sao_Paulo";
            case "MX": return "America/Mexico_City";
            case "AE": return "Asia/Dubai";
            case "HK": return "Asia/Hong_Kong";
            default: return "";
        }
    }

    static String kodeNegara(String namaConfig) {
        String atas = namaConfig.toUpperCase(Locale.US);
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:^|[^A-Z])([A-Z]{2})(?:[^A-Z]|$)").matcher(atas);
        while (m.find()) {
            String kode = m.group(1);
            if (!zonaNegara(kode).isEmpty()) return kode;
        }
        return "";
    }

    static String configProfil(Context ctx, String profilId) {
        return HubState.get(ctx, "wg.profil." + profilId, "");
    }

    static void simpanConfig(Context ctx, String profilId, String namaConfig) {
        HubState.set(ctx, "wg.profil." + profilId, namaConfig);
        String zona = zonaNegara(kodeNegara(namaConfig));
        if (!zona.isEmpty() && HubState.get(ctx, "zona." + profilId, "").isEmpty()) {
            HubState.set(ctx, "zona." + profilId, zona);
        }
    }

    static String zona(Context ctx, String profilId) {
        String tersimpan = HubState.get(ctx, "zona." + profilId, "");
        if (!tersimpan.isEmpty()) return tersimpan;
        String dariConfig = zonaNegara(kodeNegara(configProfil(ctx, profilId)));
        if (!dariConfig.isEmpty()) return dariConfig;
        return TimeZone.getDefault().getID();
    }

    static void simpanZona(Context ctx, String profilId, String zona) {
        HubState.set(ctx, "zona." + profilId, zona);
    }
}
