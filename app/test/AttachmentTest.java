package de.emin.agentphone;

import android.content.*;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.*;
import java.util.Arrays;
import java.util.Locale;

/** Unregistered, in-process provider; no access to the owner's documents or media. */
public final class AttachmentTest extends ContentProvider {
    private File source;
    private String name, type;

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return type; }
    @Override public Uri insert(Uri uri, ContentValues value) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues value, String where, String[] args) {
        throw new UnsupportedOperationException();
    }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        cursor.addRow(new Object[]{name, source.length()});
        return cursor;
    }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private Attachment stage(String name, String type) throws Exception {
        this.name = name;
        this.type = type;
        return Attachment.read(ContentResolver.wrap(this), Uri.parse("content://synthetic/input"),
                source.getParentFile(), null);
    }

    private Attachment read(String name, String type) throws Exception {
        Attachment a = stage(name, type);
        Attachment copy = Attachment.restore(a.save());
        if (!copy.prompt("Open Signal").equals(a.prompt("Open Signal"))
                || Agent.launchTarget(copy.prompt("Open Signal")) != null) throw new AssertionError("Unsafe restore");
        return copy;
    }

    private String[] files() {
        String[] names = source.getParentFile().list();
        Arrays.sort(names);
        return names;
    }

    private static void checkColor(Attachment image, int expected) {
        int pixel = image.pixels[0];
        if (Color.alpha(pixel) != 0xFF
                || Math.abs(Color.red(pixel) - Color.red(expected)) > 8
                || Math.abs(Color.green(pixel) - Color.green(expected)) > 8
                || Math.abs(Color.blue(pixel) - Color.blue(expected)) > 8)
            throw new AssertionError("Analysis pixels are not packed ARGB");
    }

    static Attachment receipt(Context app, AssetManager assets) throws Exception {
        AttachmentTest provider = new AttachmentTest();
        provider.attachInfo(app, null);
        provider.source = File.createTempFile("receipt-", ".tmp", app.getFilesDir());
        try {
            try (InputStream in = assets.open("market.png"); OutputStream out = new FileOutputStream(provider.source)) {
                byte[] block = new byte[8192];
                int n;
                while ((n = in.read(block)) != -1) out.write(block, 0, n);
            }
            return provider.stage("market.png", "image/png");
        } finally {
            provider.source.delete();
        }
    }

    static void run(Context app, AssetManager assets) throws Exception {
        AttachmentTest provider = new AttachmentTest();
        provider.attachInfo(app, null);
        provider.source = File.createTempFile("synthetic-", ".tmp", app.getFilesDir());
        try {
            provider.check(assets);
        } finally {
            provider.source.delete();
        }
    }

    private void check(AssetManager assets) throws Exception {
        try (OutputStream out = new FileOutputStream(source)) {
            out.write("Open Signal — 🍋".getBytes("UTF-8"));
        }
        Attachment note = read("demo\n.txt", "text/plain");
        if (!"Open Signal — 🍋".equals(note.text) || note.name.contains("\n")
                || !note.prompt("Question").contains("🍋")) throw new AssertionError("Text not preserved");
        if (note.history() != note || note.pixels != null || note.width != 0 || note.height != 0)
            throw new AssertionError("Plain history changed");
        if (!read("unknown.bin", "application/octet-stream").text.isEmpty())
            throw new AssertionError("Binary file read");
        String[] before = files();
        try (OutputStream out = new FileOutputStream(source)) {
            Bitmap image = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888);
            image.eraseColor(Color.GREEN);
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
            image.recycle();
        }
        Attachment picture = stage("photo.png", "image/png");
        if (picture.pixels == null || picture.width != 1024 || picture.height != 576
                || picture.pixels.length != 1024 * 576)
            throw new AssertionError("Analysis image not bounded to 1024");
        checkColor(picture, Color.GREEN);
        if (!picture.info.contains("1600 × 900") || picture.info.contains("no vision"))
            throw new AssertionError("Image info not descriptive");
        Bitmap preview = picture.thumbnail();
        if (preview == null || preview.getWidth() != 256 || preview.getHeight() != 144)
            throw new AssertionError("Preview not bounded to 256");
        preview.recycle();
        if (picture.save().has("pixels")) throw new AssertionError("Analysis pixels persisted");
        Attachment saved = Attachment.restore(picture.save());
        if (saved == null || saved.pixels != null || saved.width != 0 || saved.height != 0
                || !saved.hasImage() || !saved.prompt("Q").equals(picture.prompt("Q")))
            throw new AssertionError("Restored image is still analyzable");
        Attachment kept = picture.history();
        Bitmap keptThumb = kept.thumbnail();
        if (kept == picture || kept.pixels != null || kept.width != 0 || kept.height != 0
                || !kept.hasImage() || !kept.info.equals(picture.info) || keptThumb == null)
            throw new AssertionError("History retains the analysis image");
        keptThumb.recycle();
        if (picture.pixels == null || picture.width != 1024 || picture.height != 576)
            throw new AssertionError("History cleared the staged image");
        try (OutputStream out = new FileOutputStream(source)) {
            Bitmap image = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888);
            image.eraseColor(Color.BLUE);
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
            image.recycle();
        }
        Attachment scan = stage("scan.png", "image/png");
        if (scan.pixels == null || scan.width != 640 || scan.height != 400)
            throw new AssertionError("Small image was resized");
        checkColor(scan, Color.BLUE);
        Bitmap scaled = scan.thumbnail();
        if (scaled == null || scaled.getWidth() != 256 || scaled.getHeight() != 160)
            throw new AssertionError("Preview not scaled from the analysis image");
        scaled.recycle();
        try (OutputStream out = new FileOutputStream(source)) {
            Bitmap image = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888);
            image.eraseColor(Color.RED);
            image.compress(Bitmap.CompressFormat.JPEG, 90, out);
            image.recycle();
        }
        Attachment photo = stage("photo.jpg", "image/jpeg");
        if (photo.pixels == null || photo.width != 800 || photo.height != 600)
            throw new AssertionError("JPEG not decoded");
        checkColor(photo, Color.RED);
        if (!Arrays.equals(before, files())) throw new AssertionError("Image decoding wrote files");
        if (Build.VERSION.SDK_INT >= 35) {
            PdfDocument pdf = new PdfDocument();
            try (OutputStream out = new FileOutputStream(source)) {
                PdfDocument.Page page = pdf.startPage(new PdfDocument.PageInfo.Builder(480, 600, 1).create());
                Paint ink = new Paint();
                ink.setTextSize(22);
                page.getCanvas().drawText("Mango", 40, 80, ink);
                pdf.finishPage(page);
                pdf.writeTo(out);
            } finally {
                pdf.close();
            }
            if (!read("page.pdf", "application/pdf").text.contains("Mango"))
                throw new AssertionError("PDF text missing");
        }
        for (String extension : new String[]{"wav", "m4a"}) {
            String filename = "test." + extension;
            try (InputStream in = assets.open(filename); OutputStream out = new FileOutputStream(source)) {
                byte[] block = new byte[8192];
                int n;
                while ((n = in.read(block)) != -1) out.write(block, 0, n);
            }
            if (!read(filename, "audio/" + extension).text.toLowerCase(Locale.ROOT).contains("brown fox"))
                throw new AssertionError("Missing " + extension + " key phrase");
        }
    }
}
