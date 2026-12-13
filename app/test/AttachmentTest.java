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

    private Attachment read(String name, String type) throws Exception {
        this.name = name;
        this.type = type;
        Attachment a = Attachment.read(ContentResolver.wrap(this), Uri.parse("content://synthetic/input"),
                source.getParentFile(), null);
        Attachment copy = Attachment.restore(a.save());
        if (!copy.prompt("Open Signal").equals(a.prompt("Open Signal"))
                || Agent.launchTarget(copy.prompt("Open Signal")) != null) throw new AssertionError("Unsafe restore");
        return copy;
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
        if (!read("unknown.bin", "application/octet-stream").text.isEmpty())
            throw new AssertionError("Binary file read");
        try (OutputStream out = new FileOutputStream(source)) {
            Bitmap image = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888);
            image.eraseColor(Color.GREEN);
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
            image.recycle();
        }
        Attachment picture = read("photo.png", "image/png");
        if (!picture.hasImage() || picture.thumbnail().getWidth() > 256 || !picture.text.isEmpty())
            throw new AssertionError("Image preview missing or oversized");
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
