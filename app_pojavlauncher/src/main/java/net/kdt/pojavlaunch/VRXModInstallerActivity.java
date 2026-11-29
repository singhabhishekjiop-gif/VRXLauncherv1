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

public class VRXModInstallerActivity extends BaseActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout results;
    private EditText searchBox;
    private TextView status;
    private File modsDir;
    private String minecraftVersion;
    private String selectedLoader = "";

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
        if (!modsDir.exists()) modsDir.mkdirs();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18, 16, 18, 12);
        root.setBackgroundColor(0xFF151515);
        TextView heading = new TextView(this);
        heading.setText("VRX MOD INSTALLER");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(22);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 52));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setHint("Search Minecraft mods...");
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setHintTextColor(0xFFAAAAAA);
        searchBox.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF9C65D6));
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, 54, 1));
        Button search = new Button(this);
        search.setText("SEARCH");
        searchRow.addView(search, new LinearLayout.LayoutParams(-2, 54));
        root.addView(searchRow);

        Spinner loaderSpinner = new Spinner(this);
        String[] loaderOptions = {"Any mod loader", "Fabric", "Forge", "NeoForge", "Quilt"};
        ArrayAdapter<String> loaderAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, loaderOptions);
        loaderAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        loaderSpinner.setAdapter(loaderAdapter);
        root.addView(loaderSpinner, new LinearLayout.LayoutParams(-1, 48));
        loaderSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                selectedLoader = position == 0 ? "" : loaderOptions[position].toLowerCase(java.util.Locale.ROOT);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { selectedLoader = ""; }
        });

        status = new TextView(this);
        status.setText("Search mods from Modrinth. " + (minecraftVersion == null ? "Choose a Minecraft profile for version filtering." : "Profile version: Minecraft " + minecraftVersion));
        status.setTextColor(0xFFBBBBBB);
        status.setPadding(4, 12, 4, 12);
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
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
        card.setPadding(14, 12, 14, 12);
        card.setBackgroundColor(0xFF25212B);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 5, 0, 5);
        results.addView(card, params);
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(17);
        name.setTypeface(null, 1);
        card.addView(name);
        TextView detail = new TextView(this);
        detail.setText(description);
        detail.setTextColor(0xFFBBBBBB);
        detail.setMaxLines(3);
        card.addView(detail);
        Button install = new Button(this);
        install.setText("INSTALL LATEST");
        card.addView(install);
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
                download(selectedFile.getString("url"), destination);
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

    private void download(String address, File destination) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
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

    private void showStatus(String message) {
        runOnUiThread(() -> status.setText(message));
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
