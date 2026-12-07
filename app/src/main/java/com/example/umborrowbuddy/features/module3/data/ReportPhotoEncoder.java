package com.example.umborrowbuddy.features.module3.data;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import com.example.umborrowbuddy.features.module3.model.ReportPhoto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Turns a picked or captured image into a JPEG small enough for a Firestore document
 * ({@link ReportPhoto#MAX_BYTES}). Re-encoding from pixels also drops the original file's
 * metadata, such as GPS location and camera details. Call it off the main thread.
 */
public final class ReportPhotoEncoder {

    private static final int[] SIDES = {ReportPhoto.MAX_SIDE_PX, 1200, 900, 640};
    private static final int[] QUALITIES = {85, 75, 65, 55, 45};

    private ReportPhotoEncoder() { }

    /** @throws IOException when the image can't be read or decoded */
    @WorkerThread
    @NonNull
    public static byte[] encode(@NonNull ContentResolver resolver, @NonNull Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = open(resolver, uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not a readable image");
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = ReportPhoto.sampleSizeFor(bounds.outWidth, bounds.outHeight,
                ReportPhoto.MAX_SIDE_PX);
        Bitmap decoded;
        try (InputStream in = open(resolver, uri)) {
            decoded = BitmapFactory.decodeStream(in, null, options);
        }
        if (decoded == null) {
            throw new IOException("Not a readable image");
        }
        int rotation = readRotation(resolver, uri);

        for (int side : SIDES) {
            Bitmap scaled = scaleAndRotate(decoded, side, rotation);
            try {
                for (int quality : QUALITIES) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out);
                    if (out.size() <= ReportPhoto.MAX_BYTES) {
                        return out.toByteArray();
                    }
                }
            } finally {
                if (scaled != decoded) {
                    scaled.recycle();
                }
            }
        }
        throw new IOException("Image is too detailed to fit the size limit");
    }

    @NonNull
    private static InputStream open(@NonNull ContentResolver resolver, @NonNull Uri uri) throws IOException {
        InputStream in = resolver.openInputStream(uri);
        if (in == null) {
            throw new IOException("Image could not be opened");
        }
        return in;
    }

    /** Clockwise degrees from the EXIF orientation tag; 0 when absent or unreadable. */
    private static int readRotation(@NonNull ContentResolver resolver, @NonNull Uri uri) {
        try (InputStream in = open(resolver, uri)) {
            int orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90: return 90;
                case ExifInterface.ORIENTATION_ROTATE_180: return 180;
                case ExifInterface.ORIENTATION_ROTATE_270: return 270;
                default: return 0;
            }
        } catch (IOException | RuntimeException unreadable) {
            return 0;
        }
    }

    @NonNull
    private static Bitmap scaleAndRotate(@NonNull Bitmap source, int maxSide, int rotation) {
        int[] size = ReportPhoto.fitWithin(source.getWidth(), source.getHeight(), maxSide);
        if (rotation == 0 && size[0] == source.getWidth() && size[1] == source.getHeight()) {
            return source;
        }
        Matrix matrix = new Matrix();
        matrix.postScale((float) size[0] / source.getWidth(), (float) size[1] / source.getHeight());
        matrix.postRotate(rotation);
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
    }
}
