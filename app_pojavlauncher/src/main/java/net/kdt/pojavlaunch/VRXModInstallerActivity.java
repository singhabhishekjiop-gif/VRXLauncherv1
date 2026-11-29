package net.kdt.pojavlaunch;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipFile;

public class VRXModInstallerActivity extends BaseActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout results;
    private EditText searchBox;
    private TextView status;
    private File modsDir;
    private String minecraftVersion;
    private String selectedLoader = "";

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private android.graphics.drawable.GradientDrawable panel(int color, int radius) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), 0xFF393044);
        return drawable;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("VRX Mod Installer");
        String key = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
        LauncherProfiles.load();
        MinecraftProfile profile = LauncherProfiles.mainProfileJson == null ? null :
                LauncherProfiles.mainProfileJson.profiles.get(key);
        File gameDir = profile == null ? new File(Tools.DIR_GAME_NEW) : Tools.getGameDirPath(profile);
        minecraftVersion = profile == null ? null : profile.lastVersionId;
        if (minecraftVersion != null && (minecraftVersion.startsWith("latest-") || minecraftVersion.trim().isEmpty())) minecraftVersion = null;
        modsDir = new File(gameDir, "mods");
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            Toast.makeText(this, "Could not create the mods folder", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(8));
        root.setBackgroundColor(0xFF100D16);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18), dp(16), dp(18), dp(16));
        hero.setBackground(panel(0xFF21182D, 20));
        TextView brand = text("VRX  /  MOD HUB", 12, 0xFFC69AFF);
        brand.setTypeface(null, 1);
        hero.addView(brand);
        TextView heading = text("Discover your\nnext Minecraft mod", 25, 0xFFFFFFFF);
        heading.setTypeface(null, 1);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.topMargin = dp(8);
        hero.addView(heading, headingParams);
        TextView subtitle = text("Find and install mods directly into your active game profile.", 13, 0xFFBDB4C9);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(7);
        hero.addView(subtitle, subParams);
        TextView profileInfo = text("PROFILE  •  " + (minecraftVersion == null ? "Default game directory" : "Minecraft " + minecraftVersion), 11, 0xFFE0C9FF);
        profileInfo.setPadding(dp(10), dp(8), dp(10), dp(8));
        profileInfo.setBackground(panel(0xFF30223F, 10));
        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-2, -2);
        profileParams.topMargin = dp(14);
        hero.addView(profileInfo, profileParams);
        root.addView(hero, new LinearLayout.LayoutParams(-1, -2));

        TextView searchLabel = text("SEARCH MODS", 12, 0xFFD8C9E8);
        searchLabel.setTypeface(null, 1);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(18);
        labelParams.bottomMargin = dp(7);
        root.addView(searchLabel, labelParams);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(10), 0, dp(6), 0);
        searchRow.setBackground(panel(0xFF211C29, 14));
        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(15);
        searchBox.setPadding(dp(8), 0, dp(8), 0);
        searchBox.setHint("Search mods, e.g. Sodium...");
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setHintTextColor(0xFF8F849C);
        searchBox.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, dp(52), 1));
        Button search = new Button(this);
        search.setText("SEARCH");
        search.setTextSize(12);
        search.setTextColor(0xFFFFFFFF);
        search.setAllCaps(false);
        search.setBackground(panel(0xFF8646C7, 12));
        searchRow.addView(search, new LinearLayout.LayoutParams(dp(100), dp(42)));
        root.addView(searchRow);

        LinearLayout filterPanel = new LinearLayout(this);
        filterPanel.setOrientation(LinearLayout.VERTICAL);
        filterPanel.setPadding(dp(12), dp(8), dp(12), dp(8));
        filterPanel.setBackground(panel(0xFF1C1723, 14));
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, -2);
        filterParams.topMargin = dp(10);
        root.addView(filterPanel, filterParams);
        TextView filterLabel = text("MOD LOADER FILTER", 10, 0xFFAFA2BC);
        filterLabel.setTypeface(null, 1);
        filterPanel.addView(filterLabel);
        Spinner loaderSpinner = new Spinner(this);
        String[] loaderOptions = {"Any mod loader", "Fabric", "Forge", "NeoForge", "Quilt"};
        ArrayAdapter<String> loaderAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, loaderOptions) {
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextColor(0xFFFFFFFF);
                view.setTextSize(14);
                return view;
            }
            @Override public View getDropDownView(int position, View convertView, android.view.ViewGroup parent) {
                TextView view = (TextView) super.getDropDownView(position, convertView, parent);
                view.setTextColor(0xFF241B2D);
                view.setPadding(dp(14), dp(12), dp(14), dp(12));
                return view;
            }
        };
        loaderAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        loaderSpinner.setAdapter(loaderAdapter);
        filterPanel.addView(loaderSpinner, new LinearLayout.LayoutParams(-1, dp(42)));
        loaderSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                selectedLoader = position == 0 ? "" : loaderOptions[position].toLowerCase(java.util.Locale.ROOT);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { selectedLoader = ""; }
        });

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(dp(4), dp(12), dp(4), dp(8));
        status = text("READY  •  Search Modrinth to explore mods", 12, 0xFFBDB4C9);
        statusRow.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(statusRow);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setClipToPadding(false);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setPadding(0, dp(2), 0, dp(16));
        scroll.addView(results, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        search.setOnClickListener(v -> searchMods());
        searchBox.setOnEditorActionListener((v, actionId, event) -> { searchMods(); return true; });
    }

    private void searchMods() {
        String query = searchBox.getText().toString().trim();
        if (query.isEmpty()) {
            searchBox.setError("Enter a mod name");
            return;
        }
        status.setText("Searching Modrinth...");
        results.removeAllViews();
        worker.execute(() -> {
            try {
                String encoded = URLEncoder.encode(query, "UTF-8");
                String facets = "[[\"project_type:mod\"]" + (minecraftVersion == null ? "" : ",[\"versions:" + minecraftVersion + "\"]") + "]";
                String encodedFacets = URLEncoder.encode(facets, "UTF-8");
                JSONObject response = getJson("https://api.modrinth.com/v2/search?query=" + encoded
                        + "&facets=" + encodedFacets + "&limit=30");
                JSONArray hits = response.getJSONArray("hits");
                runOnUiThread(() -> {
                    status.setText(hits.length() + " results • Modrinth");
                    results.removeAllViews();
                    for (int i = 0; i < hits.length(); i++) {
                        JSONObject hit = hits.optJSONObject(i);
                        if (hit == null) continue;
                        String id = hit.optString("project_id");
                        String title = hit.optString("title", "Unknown mod");
                        String description = hit.optString("description", "");
                        addResult(title, description, id);
                    }
                    if (hits.length() == 0) status.setText("No mods found. Try another search.");
                });
            } catch (Exception e) {
                showStatus("Search failed: " + e.getMessage());
            }
        });
    }

    private void addResult(String title, String description, String projectId) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(13));
        card.setBackground(panel(0xFF211B2A, 17));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(5), 0, dp(7));
        results.addView(card, params);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon = text("✦", 22, 0xFFD3A7FF);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(panel(0xFF38264C, 12));
        top.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout titleArea = new LinearLayout(this);
        titleArea.setOrientation(LinearLayout.VERTICAL);
        titleArea.setPadding(dp(11), 0, 0, 0);
        TextView name = text(title, 16, 0xFFFFFFFF);
        name.setTypeface(null, 1);
        titleArea.addView(name);
        TextView source = text("MODRINTH PROJECT", 9, 0xFFB58BDA);
        source.setTypeface(null, 1);
        LinearLayout.LayoutParams sourceParams = new LinearLayout.LayoutParams(-2, -2);
        sourceParams.topMargin = dp(3);
        titleArea.addView(source, sourceParams);
        top.addView(titleArea, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(top);

        TextView detail = text(description == null || description.trim().isEmpty() ? "No description provided." : description, 12, 0xFFBEB5C8);
        detail.setMaxLines(3);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(11);
        card.addView(detail, detailParams);

        Button install = new Button(this);
        install.setText("↓   INSTALL MOD");
        install.setTextSize(12);
        install.setAllCaps(false);
        install.setTextColor(0xFFFFFFFF);
        install.setBackground(panel(0xFF8245C2, 12));
        LinearLayout.LayoutParams installParams = new LinearLayout.LayoutParams(-1, dp(44));
        installParams.topMargin = dp(12);
        card.addView(install, installParams);
        install.setOnClickListener(v -> installMod(projectId, title, install));
    }

    private void installMod(String projectId, String title, Button button) {
        button.setEnabled(false);
        button.setText("DOWNLOADING...");
        status.setText("Getting latest version for " + title + "...");
        worker.execute(() -> {
            File destination = null;
            try {
                StringBuilder versionFilter = new StringBuilder("?");
                if (minecraftVersion != null) versionFilter.append("game_versions=").append(URLEncoder.encode("[\"" + minecraftVersion + "\"]", "UTF-8"));
                if (!selectedLoader.isEmpty()) {
                    if (versionFilter.length() > 1) versionFilter.append("&");
                    versionFilter.append("loaders=").append(URLEncoder.encode("[\"" + selectedLoader + "\"]", "UTF-8"));
                }
                JSONArray versions = getArray("https://api.modrinth.com/v2/project/" + projectId + "/version" + (versionFilter.length() > 1 ? versionFilter.toString() : ""));
                JSONObject selectedFile = null;
                for (int i = 0; i < versions.length() && selectedFile == null; i++) {
                    JSONObject version = versions.optJSONObject(i);
                    JSONArray files = version == null ? null : version.optJSONArray("files");
                    if (files == null) continue;
                    for (int j = 0; j < files.length(); j++) {
                        JSONObject file = files.optJSONObject(j);
                        if (file != null && file.optBoolean("primary", false)
                                && file.optString("filename").toLowerCase().endsWith(".jar")) {
                            selectedFile = file;
                            break;
                        }
                    }
                    if (selectedFile == null) {
                        for (int j = 0; j < files.length(); j++) {
                            JSONObject file = files.optJSONObject(j);
                            if (file != null && file.optString("filename").toLowerCase().endsWith(".jar")) {
                                selectedFile = file;
                                break;
                            }
                        }
                    }
                }
                if (selectedFile == null) throw new Exception("No .jar file found for this project");
                String filename = new File(selectedFile.getString("filename")).getName()
                        .replaceAll("[^a-zA-Z0-9._-]", "_");
                destination = new File(modsDir, filename);
                if (destination.exists()) destination = new File(modsDir, System.currentTimeMillis() + "_" + filename);
                JSONObject hashes = selectedFile.optJSONObject("hashes");
                String expectedSha512 = hashes == null ? null : hashes.optString("sha512", null);
                download(selectedFile.getString("url"), destination, expectedSha512);
                File installed = destination;
                runOnUiThread(() -> {
                    button.setText("INSTALLED");
                    button.setEnabled(true);
                    status.setText("Installed " + installed.getName() + " in this profile's mods folder.");
                    Toast.makeText(this, "Mod installed: " + installed.getName(), Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                if (destination != null) destination.delete();
                runOnUiThread(() -> {
                    button.setText("RETRY INSTALL");
                    button.setEnabled(true);
                    status.setText("Install failed: " + e.getMessage());
                });
            }
        });
    }

    private JSONObject getJson(String address) throws Exception {
        return new JSONObject(request(address));
    }

    private JSONArray getArray(String address) throws Exception {
        return new JSONArray(request(address));
    }

    private String request(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "VRXLauncher/1.0 (Android mod installer)");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("Modrinth HTTP " + code);
            try (InputStream in = connection.getInputStream(); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                return out.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }

    private void download(String address, File destination, String expectedSha512) throws Exception {
        URL downloadUrl = new URL(address);
        if (!"https".equalsIgnoreCase(downloadUrl.getProtocol()) ||
                !(downloadUrl.getHost().equalsIgnoreCase("cdn.modrinth.com") || downloadUrl.getHost().endsWith(".modrinth.com"))) {
            throw new Exception("Untrusted download URL");
        }
        HttpURLConnection connection = (HttpURLConnection) downloadUrl.openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "VRXLauncher/1.0");
        File temporary = new File(destination.getParentFile(), destination.getName() + ".part");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("Download HTTP " + code);
            try (InputStream in = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream out = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[16384];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.getFD().sync();
            }
            if (!temporary.isFile() || temporary.length() == 0) throw new Exception("Downloaded file is empty");
            if (expectedSha512 != null && !expectedSha512.isEmpty()) {
                String actualHash = sha512(temporary);
                if (!expectedSha512.equalsIgnoreCase(actualHash)) throw new Exception("File checksum verification failed");
            }
            try (ZipFile jar = new ZipFile(temporary)) {
                if (jar.size() == 0) throw new Exception("Downloaded JAR is empty or invalid");
            } catch (java.util.zip.ZipException invalidJar) {
                throw new Exception("Downloaded file is not a valid JAR");
            }
            if (!temporary.renameTo(destination)) {
                try (InputStream in = new java.io.FileInputStream(temporary);
                     FileOutputStream out = new FileOutputStream(destination)) {
                    byte[] buffer = new byte[16384];
                    int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                }
                if (!temporary.delete()) temporary.deleteOnExit();
            }
        } catch (Exception e) {
            temporary.delete();
            throw e;
        } finally {
            connection.disconnect();
        }
    }

    private String sha512(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-512");
        try (InputStream input = new BufferedInputStream(new java.io.FileInputStream(file))) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        return result.toString();
    }

    private void showStatus(String message) {
        runOnUiThread(() -> status.setText(message));
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
