package net.kdt.pojavlaunch;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

public class VRXModManagerActivity extends BaseActivity {
    private File modsDir;
    private ListView list;
    private TextView summary;
    private final ArrayList<File> mods = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private final ArrayList<String> labels = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("VRX Mod Manager");
        String key = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
        LauncherProfiles.load();
        MinecraftProfile profile = LauncherProfiles.mainProfileJson == null ? null :
                LauncherProfiles.mainProfileJson.profiles.get(key);
        File gameDir = profile == null ? new File(Tools.DIR_GAME_NEW) : Tools.getGameDirPath(profile);
        modsDir = new File(gameDir, "mods");
        if (!modsDir.exists()) modsDir.mkdirs();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 18, 20, 12);
        root.setBackgroundColor(0xFF151515);
        TextView heading = new TextView(this);
        heading.setText("VRX MOD MANAGER");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(22);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 56));
        summary = new TextView(this);
        summary.setTextColor(0xFFBBBBBB);
        root.addView(summary, new LinearLayout.LayoutParams(-1, 42));
        Button importButton = new Button(this);
        importButton.setText("＋  Import mod (.jar)");
        root.addView(importButton, new LinearLayout.LayoutParams(-1, 52));
        importButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(intent, 741);
        });
        list = new ListView(this);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override public android.view.View getView(int position, android.view.View convertView, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                row.setTextColor(0xFFFFFFFF);
                row.setPadding(18, 18, 18, 18);
                return row;
            }
        };
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView help = new TextView(this);
        help.setText("Tap a mod to enable/disable • Long-press to delete");
        help.setTextColor(0xFF999999);
        help.setGravity(Gravity.CENTER);
        root.addView(help, new LinearLayout.LayoutParams(-1, 42));
        setContentView(root);
        list.setOnItemClickListener((parent, view, position, id) -> toggle(position));
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(position);
            return true;
        });
        refresh();
    }

    private void refresh() {
        mods.clear();
        labels.clear();
        File[] files = modsDir.listFiles(file -> file.isFile() &&
                (file.getName().toLowerCase().endsWith(".jar") ||
                 file.getName().toLowerCase().endsWith(".jar.disabled")));
        if (files != null) {
            Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
            mods.addAll(Arrays.asList(files));
            for (File file : files) {
                boolean enabled = file.getName().toLowerCase().endsWith(".jar");
                labels.add((enabled ? "● ENABLED  " : "○ DISABLED  ") + file.getName());
            }
        }
        int enabled = 0;
        for (File file : mods) if (file.getName().toLowerCase().endsWith(".jar")) enabled++;
        summary.setText(mods.size() + " mods • " + enabled + " enabled • " + (mods.size() - enabled) + " disabled");
        adapter.notifyDataSetChanged();
    }

    private void toggle(int position) {
        File file = mods.get(position);
        String name = file.getName();
        String targetName = name.toLowerCase().endsWith(".jar.disabled")
                ? name.substring(0, name.length() - ".disabled".length()) : name + ".disabled";
        File target = new File(modsDir, targetName);
        if (target.exists()) {
            Toast.makeText(this, "A mod with that name already exists", Toast.LENGTH_SHORT).show();
            return;
        }
        if (file.renameTo(target)) {
            Toast.makeText(this, targetName.endsWith(".disabled") ? "Mod disabled" : "Mod enabled", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Could not change mod state", Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void confirmDelete(int position) {
        if (position < 0 || position >= mods.size()) return;
        File file = mods.get(position);
        new AlertDialog.Builder(this).setTitle("Delete mod?")
                .setMessage("Remove " + file.getName() + " from this profile?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (file.delete()) Toast.makeText(this, "Mod deleted", Toast.LENGTH_SHORT).show();
                    else Toast.makeText(this, "Delete failed", Toast.LENGTH_SHORT).show();
                    refresh();
                }).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 741 || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String name = queryName(uri);
        if (!name.toLowerCase().endsWith(".jar")) {
            Toast.makeText(this, "Please select a .jar mod file", Toast.LENGTH_LONG).show();
            return;
        }
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            Toast.makeText(this, "Could not create mods folder", Toast.LENGTH_LONG).show();
            return;
        }
        File destination = new File(modsDir, name);
        if (destination.exists()) destination = new File(modsDir, System.currentTimeMillis() + "_" + name);
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new java.io.FileOutputStream(destination)) {
            if (in == null) throw new java.io.IOException("Unable to open selected file");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            Toast.makeText(this, "Mod imported", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            destination.delete();
            Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private String queryName(Uri uri) {
        String name = null;
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) name = cursor.getString(index);
            }
        } catch (Exception ignored) {}
        if (name == null || name.trim().isEmpty()) name = "imported-mod.jar";
        return new File(name).getName().replaceAll("[^a-zA-Z0-9._ -]", "_");
    }
}
