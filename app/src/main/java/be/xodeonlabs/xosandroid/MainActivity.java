package be.xodeonlabs.xosandroid;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** A touch-first portable workspace shell for Android 13 and later. */
public final class MainActivity extends Activity {
    private static final String PREFS = "xos-android";
    private static final String KEY_THEME = "theme";
    private static final String KEY_ACCENT = "accent";
    private static final String KEY_WALLPAPER = "wallpaper";
    private static final String KEY_DOCK_TOP = "dockTop";
    private static final String KEY_DOCK_LABELS = "dockLabels";
    private static final String KEY_MAGNIFY = "magnify";
    private static final String KEY_IMMERSIVE = "immersive";
    private static final String KEY_FOLDER_URI = "folderUri";
    private static final int PICK_WALLPAPER = 101;
    private static final int PICK_FOLDER = 102;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<View> openWindows = new ArrayList<>();
    private SharedPreferences prefs;
    private FrameLayout root;
    private FrameLayout workspace;
    private LinearLayout shell;
    private LinearLayout topBar;
    private LinearLayout dock;
    private ImageView wallpaperView;
    private TextView clock;
    private String selectedFolderLabel = "No folder selected";
    private Uri selectedFolderUri;
    private boolean startVisible;
    private int accent;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (clock != null) clock.setText(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()));
            handler.postDelayed(this, 30_000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        accent = prefs.getInt(KEY_ACCENT, Color.rgb(77, 194, 242));
        String folder = prefs.getString(KEY_FOLDER_URI, null);
        if (folder != null) {
            try { selectedFolderUri = Uri.parse(folder); selectedFolderLabel = selectedFolderUri.getLastPathSegment(); }
            catch (Exception ignored) { selectedFolderUri = null; }
        }
        buildDesktop();
        setContentView(root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets system = insets.getInsets(WindowInsets.Type.systemBars());
            if (shell != null) shell.setPadding(0, system.top, 0, system.bottom);
            return insets;
        });
        root.requestApplyInsets();
        setXosImmersive(prefs.getBoolean(KEY_IMMERSIVE, false));
        handler.post(clockTick);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(clockTick);
        super.onDestroy();
    }

    private void buildDesktop() {
        root = new FrameLayout(this);
        root.setFocusableInTouchMode(true);
        root.setBackgroundColor(themeBackground());

        ImageView wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wallpaper, new FrameLayout.LayoutParams(-1, -1));
        loadWallpaper(wallpaper);

        shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));

        topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), dp(4), dp(10), dp(4));
        topBar.setBackground(roundRect(themeSurface(), dp(16), 0x443D647C, dp(1)));
        LinearLayout.LayoutParams topParams = new LinearLayout.LayoutParams(-1, dp(52));
        topParams.setMargins(dp(10), dp(8), dp(10), dp(5));
        shell.addView(topBar, topParams);

        TextView brand = text("✦  XOS", 16, Color.WHITE, true);
        brand.setContentDescription("XOS home");
        topBar.addView(brand, new LinearLayout.LayoutParams(0, -1, 1));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setOnClickListener(v -> toggleStart());
        Button quick = smallButton("☰", "Open app menu");
        topBar.addView(quick);
        quick.setOnClickListener(v -> toggleStart());
        clock = text("", 13, Color.WHITE, true);
        clock.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        clock.setPadding(dp(8), 0, dp(3), 0);
        topBar.addView(clock);

        workspace = new FrameLayout(this);
        workspace.setFocusableInTouchMode(true);
        LinearLayout.LayoutParams workParams = new LinearLayout.LayoutParams(-1, 0, 1);
        workParams.setMargins(dp(12), dp(2), dp(12), dp(3));
        shell.addView(workspace, workParams);
        populateDesktop();

        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(dp(8), dp(5), dp(8), dp(5));
        dock.setBackground(roundRect(themeSurface(), dp(22), 0x667EA7C1, dp(1)));
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(-2, dp(72));
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        dockParams.setMargins(dp(12), dp(4), dp(12), dp(12));
        shell.addView(dock, dockParams);
        populateDock();
        dock.setOnHoverListener((v, event) -> magnifyDock(event));
        updateClockColor();
    }

    private void populateDesktop() {
        workspace.removeAllViews();
        TextView hint = text("Your portable workspace", 18, Color.WHITE, true);
        hint.setShadowLayer(dp(4), 0, dp(1), Color.BLACK);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        hintParams.setMargins(dp(14), dp(14), dp(14), 0);
        workspace.addView(hint, hintParams);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(getResources().getConfiguration().orientation == 2 ? 5 : 3);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        FrameLayout.LayoutParams gridParams = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.START);
        gridParams.setMargins(dp(5), dp(64), dp(5), 0);
        workspace.addView(grid, gridParams);
        addDesktopApp(grid, "📁", "Files", this::openFiles);
        addDesktopApp(grid, "📝", "Notes", this::openNotes);
        addDesktopApp(grid, "🎨", "Personalize", this::openSettings);
        addDesktopApp(grid, "▦", "Apps", this::openApps);
        addDesktopApp(grid, "🌐", "Browser", this::openBrowser);
        addDesktopApp(grid, "ⓘ", "About", this::openAbout);
    }

    private void addDesktopApp(GridLayout grid, String icon, String label, Runnable action) {
        LinearLayout item = appIcon(icon, label, action);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = dp(94);
        params.height = dp(98);
        params.setMargins(dp(2), dp(2), dp(2), dp(2));
        grid.addView(item, params);
    }

    private LinearLayout appIcon(String icon, String label, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setFocusable(true);
        item.setClickable(true);
        item.setContentDescription(label + " app");
        TextView glyph = text(icon, 31, Color.WHITE, false);
        glyph.setGravity(Gravity.CENTER);
        item.addView(glyph, new LinearLayout.LayoutParams(-1, dp(54)));
        TextView title = text(label, 12, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(dp(3), 0, 1, Color.BLACK);
        item.addView(title, new LinearLayout.LayoutParams(-1, dp(28)));
        item.setOnClickListener(v -> action.run());
        item.setOnLongClickListener(v -> { Toast.makeText(this, label, Toast.LENGTH_SHORT).show(); return true; });
        item.setOnFocusChangeListener((v, focused) -> item.setBackground(focused ? roundRect(0x664A7794, dp(14), accent, dp(1)) : null));
        return item;
    }

    private void populateDock() {
        dock.removeAllViews();
        addDockItem("✦", "Start", this::toggleStart);
        addDockItem("📁", "Files", this::openFiles);
        addDockItem("📝", "Notes", this::openNotes);
        addDockItem("🎨", "Settings", this::openSettings);
        addDockItem("▦", "Apps", this::openApps);
        boolean top = prefs.getBoolean(KEY_DOCK_TOP, false);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) dock.getLayoutParams();
        if (top) {
            shell.removeView(dock);
            int index = shell.indexOfChild(workspace);
            shell.addView(dock, index, lp);
        } else {
            shell.removeView(dock);
            shell.addView(dock, lp);
        }
    }

    private void addDockItem(String glyph, String label, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setFocusable(true);
        item.setClickable(true);
        TextView icon = text(glyph, 26, Color.WHITE, false);
        icon.setGravity(Gravity.CENTER);
        item.addView(icon, new LinearLayout.LayoutParams(dp(54), dp(40)));
        if (prefs.getBoolean(KEY_DOCK_LABELS, true)) {
            TextView caption = text(label, 9, Color.WHITE, false);
            caption.setGravity(Gravity.CENTER);
            item.addView(caption, new LinearLayout.LayoutParams(dp(58), dp(18)));
        }
        item.setContentDescription(label);
        item.setOnClickListener(v -> action.run());
        item.setOnHoverListener((v, event) -> {
            if (!prefs.getBoolean(KEY_MAGNIFY, true)) return false;
            if (event.getAction() == MotionEvent.ACTION_HOVER_ENTER) item.animate().scaleX(1.18f).scaleY(1.18f).translationY(-dp(4)).setDuration(100).start();
            if (event.getAction() == MotionEvent.ACTION_HOVER_EXIT) item.animate().scaleX(1f).scaleY(1f).translationY(0).setDuration(130).start();
            return true;
        });
        item.setOnFocusChangeListener((v, focused) -> item.setBackground(focused ? roundRect(0x554A7794, dp(12), accent, dp(1)) : null));
        dock.addView(item, new LinearLayout.LayoutParams(dp(60), -1));
    }

    private boolean magnifyDock(MotionEvent event) {
        if (!prefs.getBoolean(KEY_MAGNIFY, true)) return false;
        if (event.getAction() != MotionEvent.ACTION_HOVER_MOVE && event.getAction() != MotionEvent.ACTION_HOVER_ENTER && event.getAction() != MotionEvent.ACTION_HOVER_EXIT) return false;
        for (int i = 0; i < dock.getChildCount(); i++) {
            View child = dock.getChildAt(i);
            if (event.getAction() == MotionEvent.ACTION_HOVER_EXIT) {
                child.animate().scaleX(1f).scaleY(1f).translationY(0).setDuration(120).start();
                continue;
            }
            float center = child.getX() + child.getWidth() / 2f;
            float distance = Math.abs(center - event.getX());
            float strength = Math.max(0, 1f - distance / dp(120));
            float scale = 1f + strength * .22f;
            child.animate().scaleX(scale).scaleY(scale).translationY(-strength * dp(5)).setDuration(70).start();
        }
        return true;
    }

    private void toggleStart() {
        if (startVisible) { closeStart(); return; }
        startVisible = true;
        FrameLayout panel = new FrameLayout(this);
        panel.setBackground(roundRect(themeSurface(), dp(22), 0x77527591, dp(1)));
        panel.setElevation(dp(18));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView title = text("XOS Launcher", 20, Color.WHITE, true);
        content.addView(title);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search XOS apps");
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        content.addView(search, new LinearLayout.LayoutParams(-1, dp(50)));
        GridLayout apps = new GridLayout(this);
        apps.setColumnCount(3);
        content.addView(apps);
        addDesktopApp(apps, "📁", "Files", () -> { closeStart(); openFiles(); });
        addDesktopApp(apps, "📝", "Notes", () -> { closeStart(); openNotes(); });
        addDesktopApp(apps, "🎨", "Settings", () -> { closeStart(); openSettings(); });
        addDesktopApp(apps, "▦", "Apps", () -> { closeStart(); openApps(); });
        addDesktopApp(apps, "🌐", "Browser", () -> { closeStart(); openBrowser(); });
        addDesktopApp(apps, "ⓘ", "About", () -> { closeStart(); openAbout(); });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                String query = value.toString().trim().toLowerCase(Locale.ROOT);
                for (int i = 0; i < apps.getChildCount(); i++) {
                    View app = apps.getChildAt(i);
                    CharSequence description = app.getContentDescription();
                    app.setVisibility(query.isEmpty() || (description != null && description.toString().toLowerCase(Locale.ROOT).contains(query)) ? View.VISIBLE : View.GONE);
                }
            }
            @Override public void afterTextChanged(Editable value) { }
        });
        panel.addView(content);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(dp(12), dp(12), dp(12), dp(86));
        root.addView(panel, lp);
        panel.setTag("start-panel");
        search.setOnEditorActionListener((v, action, event) -> {
            for (int i = 0; i < apps.getChildCount(); i++) {
                View app = apps.getChildAt(i);
                if (app.getVisibility() == View.VISIBLE) { app.performClick(); return true; }
            }
            return true;
        });
    }

    private void closeStart() {
        startVisible = false;
        View panel = root.findViewWithTag("start-panel");
        if (panel != null) root.removeView(panel);
    }

    private void openFiles() {
        LinearLayout body = verticalContent();
        TextView help = text("XOS uses Android's folder picker. Choose a folder you want available in this portable workspace.", 14, 0xFFD8E5ED, false);
        body.addView(help, new LinearLayout.LayoutParams(-1, -2));
        Button choose = button("Choose a folder on this device");
        body.addView(choose);
        choose.setOnClickListener(v -> pickFolder());
        TextView location = text(selectedFolderLabel, 13, 0xFFB7CBD7, false);
        location.setPadding(0, dp(6), 0, dp(6));
        body.addView(location);
        ScrollView scroll = new ScrollView(this);
        LinearLayout listing = new LinearLayout(this);
        listing.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listing);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (selectedFolderUri != null) listFolder(selectedFolderUri, DocumentsContract.getTreeDocumentId(selectedFolderUri), location, listing);
        showWindow("Files", body);
    }

    private void pickFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_FOLDER);
    }

    private void pickWallpaper() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_WALLPAPER);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try { getContentResolver().takePersistableUriPermission(uri, flags); } catch (SecurityException ignored) { }
        if (requestCode == PICK_FOLDER) {
            selectedFolderUri = uri;
            selectedFolderLabel = uri.getLastPathSegment() == null ? uri.toString() : uri.getLastPathSegment();
            prefs.edit().putString(KEY_FOLDER_URI, uri.toString()).apply();
            Toast.makeText(this, "Folder connected to XOS", Toast.LENGTH_SHORT).show();
            openFiles();
        } else if (requestCode == PICK_WALLPAPER) {
            prefs.edit().putString(KEY_WALLPAPER, uri.toString()).apply();
            if (wallpaperView != null) loadWallpaper(wallpaperView);
        }
    }

    private void listFolder(Uri treeUri, String currentDocumentId, TextView location, LinearLayout listing) {
        listing.removeAllViews();
        try {
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocumentId);
            String[] projection = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};
            try (Cursor cursor = getContentResolver().query(childrenUri, projection, null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME + " COLLATE NOCASE")) {
                if (cursor == null) throw new IllegalStateException("Android could not read this folder.");
                while (cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    Button row = button((DocumentsContract.Document.MIME_TYPE_DIR.equals(mime) ? "📁  " : "📄  ") + name);
                    listing.addView(row);
                    row.setOnClickListener(v -> {
                        if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                            listFolder(treeUri, id, location, listing);
                            location.setText(name);
                        } else openDocument(treeUri, id, mime);
                    });
                }
                if (listing.getChildCount() == 0) listing.addView(text("This folder is empty.", 13, 0xFFB7CBD7, false));
            }
        } catch (Exception ex) { listing.addView(text("Could not read the selected folder: " + ex.getMessage(), 13, 0xFFFFB5B5, false)); }
    }

    private void openDocument(Uri treeUri, String documentId, String mime) {
        try {
            Uri uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
            Intent open = new Intent(Intent.ACTION_VIEW);
            open.setDataAndType(uri, mime == null ? "*/*" : mime);
            open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(open, "Open with"));
        } catch (Exception ex) { Toast.makeText(this, "No app can open this file.", Toast.LENGTH_SHORT).show(); }
    }

    private void openNotes() {
        LinearLayout body = verticalContent();
        body.addView(text(selectedFolderUri == null
                ? "Notes are stored privately on this phone. Choose a folder in Files to save a portable XOS-Notes.txt instead."
                : "Notes are saved as XOS-Notes.txt in the folder you connected in Files.", 13, 0xFFB7CBD7, false));
        EditText note = new EditText(this);
        note.setGravity(Gravity.TOP | Gravity.START);
        note.setHint("Write a note…");
        note.setText(readNote());
        body.addView(note, new LinearLayout.LayoutParams(-1, 0, 1));
        Button save = button("Save note");
        body.addView(save);
        save.setOnClickListener(v -> {
            try {
                saveNote(note.getText().toString());
                Toast.makeText(this, selectedFolderUri == null ? "Saved on this device" : "Saved in the selected XOS folder", Toast.LENGTH_SHORT).show();
            } catch (Exception ex) { Toast.makeText(this, "Could not save note: " + ex.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
        showWindow("Notes", body);
    }

    private String readNote() {
        try {
            Uri portable = findPortableNote();
            if (portable != null) {
                try (InputStream input = getContentResolver().openInputStream(portable)) {
                    if (input != null) return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                }
            }
        } catch (Exception ignored) { }
        try (java.io.InputStream input = openFileInput("portable-note.txt")) {
            return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ignored) { return ""; }
    }

    private void saveNote(String value) throws Exception {
        if (selectedFolderUri != null) {
            Uri note = findPortableNote();
            if (note == null) {
                String rootId = DocumentsContract.getTreeDocumentId(selectedFolderUri);
                Uri parent = DocumentsContract.buildDocumentUriUsingTree(selectedFolderUri, rootId);
                note = DocumentsContract.createDocument(getContentResolver(), parent, "text/plain", "XOS-Notes.txt");
            }
            if (note == null) throw new IllegalStateException("Android could not create XOS-Notes.txt in that folder.");
            try (java.io.OutputStream output = getContentResolver().openOutputStream(note, "wt")) {
                if (output == null) throw new IllegalStateException("Android could not write the note file.");
                output.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            return;
        }
        try (java.io.FileOutputStream output = openFileOutput("portable-note.txt", MODE_PRIVATE)) {
            output.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private Uri findPortableNote() throws Exception {
        if (selectedFolderUri == null) return null;
        String rootId = DocumentsContract.getTreeDocumentId(selectedFolderUri);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(selectedFolderUri, rootId);
        String[] projection = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(children, projection, null, null, null)) {
            if (cursor == null) return null;
            while (cursor.moveToNext()) {
                if ("XOS-Notes.txt".equalsIgnoreCase(cursor.getString(1)))
                    return DocumentsContract.buildDocumentUriUsingTree(selectedFolderUri, cursor.getString(0));
            }
        }
        return null;
    }

    private void openSettings() {
        LinearLayout body = verticalContent();
        addSection(body, "Personalization");
        addSettingChoice(body, "Theme", new String[]{"Midnight", "Paper light", "Ocean", "Forest", "Rose"}, new int[]{0, 1, 2, 3, 4}, index -> { prefs.edit().putInt(KEY_THEME, index).apply(); applyTheme(); });
        addSettingChoice(body, "Accent", new String[]{"Sky", "Mint", "Rose", "Amber", "Violet"}, new int[]{Color.rgb(77,194,242), Color.rgb(93,220,166), Color.rgb(255,111,145), Color.rgb(255,188,88), Color.rgb(183,139,255)}, value -> { accent = value; prefs.edit().putInt(KEY_ACCENT, value).apply(); applyTheme(); });
        Button wallpaper = button("Choose wallpaper image");
        body.addView(wallpaper);
        wallpaper.setOnClickListener(v -> pickWallpaper());
        Button clearWallpaper = button("Clear wallpaper");
        body.addView(clearWallpaper);
        clearWallpaper.setOnClickListener(v -> { prefs.edit().remove(KEY_WALLPAPER).apply(); if (wallpaperView != null) wallpaperView.setImageDrawable(null); });

        addSection(body, "Desktop and controls");
        addToggle(body, "Dock at top edge", KEY_DOCK_TOP, false, this::populateDock);
        addToggle(body, "Show dock labels", KEY_DOCK_LABELS, true, this::populateDock);
        addToggle(body, "Magnify dock icons for a mouse", KEY_MAGNIFY, true, () -> { });
        addToggle(body, "Use full screen (F11 toggles)", KEY_IMMERSIVE, false, () -> { setXosImmersive(prefs.getBoolean(KEY_IMMERSIVE, false)); });
        body.addView(text("Touch, mouse hover, click-and-drag, Escape, and F11 are supported. Android's folder picker controls which shared files XOS can access.", 13, 0xFFB7CBD7, false));
        showWindow("Personalization", body);
    }

    private interface ChoiceAction { void choose(int value); }

    private void addSettingChoice(LinearLayout body, String label, String[] names, int[] values, ChoiceAction action) {
        body.addView(text(label, 14, Color.WHITE, true));
        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setGravity(Gravity.CENTER_VERTICAL);
        ScrollView horizontal = new ScrollView(this);
        horizontal.setFillViewport(false);
        horizontal.addView(choices);
        body.addView(horizontal, new LinearLayout.LayoutParams(-1, dp(58)));
        for (int i = 0; i < names.length; i++) {
            int value = values[i];
            Button option = smallButton(names[i], "Choose " + names[i]);
            choices.addView(option);
            option.setOnClickListener(v -> action.choose(value));
        }
    }

    private void addToggle(LinearLayout body, String label, String key, boolean defaultValue, Runnable changed) {
        Button toggle = button(label + (prefs.getBoolean(key, defaultValue) ? "  ✓" : "  ○"));
        body.addView(toggle);
        toggle.setOnClickListener(v -> {
            boolean next = !prefs.getBoolean(key, defaultValue);
            prefs.edit().putBoolean(key, next).apply();
            toggle.setText(label + (next ? "  ✓" : "  ○"));
            changed.run();
        });
    }

    private void openApps() {
        LinearLayout body = verticalContent();
        body.addView(text("XOS Android tools", 14, 0xFFB7CBD7, false));
        addAppRow(body, "📁", "Files", "Browse a folder you choose", this::openFiles);
        addAppRow(body, "📝", "Notes", "Portable note stored on this device", this::openNotes);
        addAppRow(body, "🎨", "Personalization", "Themes, wallpaper, dock and controls", this::openSettings);
        addAppRow(body, "🌐", "Browser", "Open your default Android browser", this::openBrowser);
        addAppRow(body, "ⓘ", "About XOS", "Version and input support", this::openAbout);
        showWindow("Apps", body);
    }

    private void addAppRow(LinearLayout parent, String glyph, String title, String subtitle, Runnable action) {
        Button row = button(glyph + "   " + title + "\n       " + subtitle);
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setMinHeight(dp(62));
        parent.addView(row);
        row.setOnClickListener(v -> action.run());
    }

    private void openBrowser() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://xos.xodeonlabs.be"));
            startActivity(intent);
        } catch (Exception ex) { Toast.makeText(this, "No browser is available on this device.", Toast.LENGTH_SHORT).show(); }
    }

    private void openAbout() {
        LinearLayout body = verticalContent();
        body.addView(text("XOS Android 0.1.1", 22, Color.WHITE, true));
        body.addView(text("A touch-first portable workspace shell for Android 13 and newer. Use the phone touchscreen, or connect a mouse and keyboard. XOS uses Android's document picker for shared folders and keeps Notes in the app's private storage.", 15, 0xFFD8E5ED, false));
        body.addView(text("This is an early development build. It does not run Windows .exe applications or replace Android.", 13, 0xFFFFD18B, false));
        showWindow("About XOS", body);
    }

    private LinearLayout verticalContent() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(12), dp(14), dp(12));
        return content;
    }

    private void addSection(LinearLayout body, String label) {
        TextView header = text(label, 17, Color.WHITE, true);
        header.setPadding(0, dp(8), 0, dp(3));
        body.addView(header);
    }

    private void showWindow(String title, View content) {
        closeStart();
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int width = Math.min(dp(820), screenWidth - dp(28));
        int height = Math.min(dp(700), screenHeight - dp(150));
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(roundRect(themeWindow(), dp(18), accent, dp(1)));
        panel.setElevation(dp(24));

        LinearLayout titleBar = new LinearLayout(this);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setPadding(dp(12), dp(4), dp(6), dp(4));
        titleBar.setBackground(roundTop(themeSurface(), dp(18)));
        TextView titleText = text(title, 15, Color.WHITE, true);
        titleText.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.addView(titleText, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button close = smallButton("×", "Close " + title);
        titleBar.addView(close);
        close.setOnClickListener(v -> closeWindow(panel));
        panel.addView(titleBar);

        FrameLayout bodyFrame = new FrameLayout(this);
        bodyFrame.setBackgroundColor(themeWindow());
        bodyFrame.addView(content, new FrameLayout.LayoutParams(-1, -1));
        panel.addView(bodyFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView resize = text("◢", 17, accent, true);
        resize.setGravity(Gravity.CENTER);
        panel.addView(resize, new LinearLayout.LayoutParams(-1, dp(24)));
        attachDrag(titleBar, panel);
        attachResize(resize, panel);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, height, Gravity.CENTER);
        root.addView(panel, lp);
        openWindows.add(panel);
        panel.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityEvent(View host, AccessibilityEvent event) {
                super.onInitializeAccessibilityEvent(host, event);
                event.setContentDescription(title);
            }
        });
        panel.bringToFront();
    }

    private void attachDrag(View handle, View target) {
        final float[] down = new float[2];
        final int[] origin = new int[2];
        handle.setOnTouchListener((v, event) -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) target.getLayoutParams();
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX(); down[1] = event.getRawY();
                origin[0] = (int) target.getX(); origin[1] = (int) target.getY();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.leftMargin = clamp(origin[0] + (int)(event.getRawX() - down[0]), 0, root.getWidth() - target.getWidth());
                lp.topMargin = clamp(origin[1] + (int)(event.getRawY() - down[1]), 0, root.getHeight() - dp(50));
                target.setLayoutParams(lp);
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL;
        });
    }

    private void attachResize(View handle, View target) {
        final float[] down = new float[2];
        final int[] size = new int[2];
        final int[] origin = new int[2];
        handle.setOnTouchListener((v, event) -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) target.getLayoutParams();
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX(); down[1] = event.getRawY(); size[0] = target.getWidth(); size[1] = target.getHeight();
                origin[0] = (int) target.getX(); origin[1] = (int) target.getY();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.leftMargin = origin[0];
                lp.topMargin = origin[1];
                int availableWidth = Math.max(1, root.getWidth() - origin[0]);
                int availableHeight = Math.max(1, root.getHeight() - origin[1]);
                int minWidth = Math.min(dp(280), availableWidth);
                int minHeight = Math.min(dp(300), availableHeight);
                lp.width = clamp(size[0] + (int)(event.getRawX() - down[0]), minWidth, availableWidth);
                lp.height = clamp(size[1] + (int)(event.getRawY() - down[1]), minHeight, availableHeight);
                target.setLayoutParams(lp);
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL;
        });
    }

    private void closeWindow(View window) {
        root.removeView(window);
        openWindows.remove(window);
    }

    private int clamp(int value, int min, int max) { return Math.max(min, Math.min(Math.max(min, max), value)); }

    private void applyTheme() {
        root.setBackgroundColor(themeBackground());
        if (topBar != null) topBar.setBackground(roundRect(themeSurface(), dp(16), 0x443D647C, dp(1)));
        if (dock != null) dock.setBackground(roundRect(themeSurface(), dp(22), 0x667EA7C1, dp(1)));
        if (clock != null) clock.setTextColor(prefs.getInt(KEY_THEME, 0) == 1 ? 0xFF18303E : Color.WHITE);
        for (View window : openWindows) {
            window.setBackground(roundRect(themeWindow(), dp(18), accent, dp(1)));
            if (window instanceof LinearLayout && ((LinearLayout) window).getChildCount() > 0)
                ((LinearLayout) window).getChildAt(0).setBackground(roundTop(themeSurface(), dp(18)));
        }
        refreshTextColors(root);
        int systemColor = themeBackground();
        getWindow().setStatusBarColor(systemColor);
        getWindow().setNavigationBarColor(systemColor);
    }

    private void refreshTextColors(View view) {
        if (view instanceof TextView && !(view instanceof Button)) {
            TextView label = (TextView) view;
            label.setTextColor(readableColor(label.getCurrentTextColor()));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) refreshTextColors(group.getChildAt(i));
        }
    }

    private int readableColor(int color) {
        if (prefs.getInt(KEY_THEME, 0) == 1) {
            if (color == Color.WHITE || color == 0xFFD8E5ED || color == 0xFFB7CBD7 || color == 0xFFF3F8FC)
                return 0xFF18303E;
            return color;
        }
        if (color == 0xFF18303E || color == 0xFF435B69 || color == 0xFF617A89)
            return 0xFFEAF4FA;
        return color;
    }

    private void loadWallpaper(ImageView view) {
        wallpaperView = view;
        view.setImageDrawable(null);
        String value = prefs.getString(KEY_WALLPAPER, null);
        if (value == null) return;
        try (InputStream input = getContentResolver().openInputStream(Uri.parse(value))) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap != null) view.setImageBitmap(bitmap);
        } catch (Exception ignored) { prefs.edit().remove(KEY_WALLPAPER).apply(); }
    }

    private int themeBackground() {
        switch (prefs.getInt(KEY_THEME, 0)) {
            case 1: return Color.rgb(226, 237, 245);
            case 2: return Color.rgb(8, 34, 48);
            case 3: return Color.rgb(17, 39, 31);
            case 4: return Color.rgb(48, 27, 40);
            default: return Color.rgb(15, 27, 37);
        }
    }

    private int themeSurface() {
        switch (prefs.getInt(KEY_THEME, 0)) {
            case 1: return 0xE6F3F8FB;
            case 2: return 0xE60D3544;
            case 3: return 0xE61E3B2D;
            case 4: return 0xE6492A3B;
            default: return 0xE61A2A36;
        }
    }

    private int themeWindow() { return prefs.getInt(KEY_THEME, 0) == 1 ? 0xFFF4F8FB : 0xFF182732; }

    private void updateClockColor() { if (clock != null) clock.setTextColor(prefs.getInt(KEY_THEME, 0) == 1 ? 0xFF18303E : Color.WHITE); }

    private GradientDrawable roundRect(int color, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        if (strokeWidth > 0) shape.setStroke(strokeWidth, strokeColor);
        return shape;
    }

    private GradientDrawable roundTop(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadii(new float[]{radius,radius,radius,radius,0,0,0,0});
        return shape;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(readableColor(color));
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setBackground(roundRect(0xFF263A49, dp(12), 0xFF3A566A, dp(1)));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        button.setLayoutParams(lp);
        return button;
    }

    private Button smallButton(String label, String description) {
        Button button = button(label);
        button.setContentDescription(description);
        button.setMinWidth(dp(48));
        button.setPadding(dp(6), dp(4), dp(6), dp(4));
        return button;
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private void setXosImmersive(boolean enabled) {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller == null) return;
            if (enabled) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            } else controller.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
        } else {
            getWindow().setFlags(enabled ? WindowManager.LayoutParams.FLAG_FULLSCREEN : 0, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int key = event.getKeyCode();
            boolean ctrlAlt = (event.getMetaState() & (KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON)) == (KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON);
            if (key == KeyEvent.KEYCODE_F11) { toggleImmersive(); return true; }
            if (key == KeyEvent.KEYCODE_ESCAPE) {
                if (startVisible) { closeStart(); return true; }
                if (!openWindows.isEmpty()) { closeWindow(openWindows.get(openWindows.size() - 1)); return true; }
                if (prefs.getBoolean(KEY_IMMERSIVE, false)) { prefs.edit().putBoolean(KEY_IMMERSIVE, false).apply(); setXosImmersive(false); return true; }
            }
            if (ctrlAlt && key == KeyEvent.KEYCODE_S) { toggleStart(); return true; }
            if (ctrlAlt && key == KeyEvent.KEYCODE_E) { openFiles(); return true; }
            if (ctrlAlt && key == KeyEvent.KEYCODE_N) { openNotes(); return true; }
            if (key == KeyEvent.KEYCODE_MENU) { toggleStart(); return true; }
        }
        return super.dispatchKeyEvent(event);
    }

    private void toggleImmersive() {
        boolean next = !prefs.getBoolean(KEY_IMMERSIVE, false);
        prefs.edit().putBoolean(KEY_IMMERSIVE, next).apply();
        setXosImmersive(next);
    }

    @Override public void onBackPressed() {
        if (startVisible) { closeStart(); return; }
        if (!openWindows.isEmpty()) { closeWindow(openWindows.get(openWindows.size() - 1)); return; }
        if (prefs.getBoolean(KEY_IMMERSIVE, false)) { prefs.edit().putBoolean(KEY_IMMERSIVE, false).apply(); setXosImmersive(false); return; }
        super.onBackPressed();
    }
}
