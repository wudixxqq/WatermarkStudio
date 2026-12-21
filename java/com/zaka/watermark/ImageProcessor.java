package com.zaka.watermark;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** 逐张处理：解码 → 摆正 → 画水印 → 写 EXIF → 存相册 */
public class ImageProcessor {

    /** 长边上限，防止超大图 OOM */
    private static final int MAX_SIDE = 4600;
    public static final String ALBUM = "水印工坊";

    public static String formatTime(String pattern, long ts) {
        return TimeFmt.format(pattern, ts);
    }

    public static String displayName(Context ctx, Uri uri) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String s = c.getString(idx);
                    if (s != null && s.length() > 0) {
                        return s;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                c.close();
            }
        }
        String last = uri.getLastPathSegment();
        return last == null ? "image" : last;
    }

    /** 读原图的拍摄时间（毫秒），读不到返回 -1 */
    public static long readShootTime(Context ctx, Uri uri) {
        InputStream is = null;
        try {
            is = ctx.getContentResolver().openInputStream(uri);
            ExifInterface ex = new ExifInterface(is);
            String v = ex.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL);
            if (v == null) {
                v = ex.getAttribute(ExifInterface.TAG_DATETIME);
            }
            if (v != null) {
                SimpleDateFormat f = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US);
                Date d = f.parse(v);
                if (d != null) {
                    return d.getTime();
                }
            }
        } catch (Exception ignored) {
        } finally {
            close(is);
        }
        return -1;
    }

    /** 读一张小图做预览 */
    public static Bitmap decodePreview(Context ctx, Uri uri, int maxSide) throws IOException {
        return decode(ctx, uri, maxSide);
    }

    public static Uri process(Context ctx, Uri src, WatermarkConfig cfg, long ts, int index,
                              String srcName, Set<String> usedNames) throws Exception {
        Bitmap bm;
        try {
            bm = decode(ctx, src, MAX_SIDE);
        } catch (Exception e) {
            throw new Exception("读取失败");
        }
        Bitmap out = bm.copy(Bitmap.Config.ARGB_8888, true);
        if (out == null) {
            out = Bitmap.createBitmap(bm.getWidth(), bm.getHeight(), Bitmap.Config.ARGB_8888);
            new Canvas(out).drawBitmap(bm, 0, 0, null);
        }
        if (out != bm) {
            bm.recycle();
        }

        Canvas canvas = new Canvas(out);
        String timeText = formatTime(cfg.timePattern, ts);
        TargetStyles.init(ctx);
        WatermarkRenderer.draw(canvas, out.getWidth(), out.getHeight(), cfg, timeText, ts);

        // 文件名按修改后的时间命名，同一批次同一秒重名时自动加 -2、-3
        String fileName = Naming.unique(Naming.baseName(ts), usedNames) + ".jpg";

        File tmp = new File(ctx.getCacheDir(), "wm_out_" + System.nanoTime() + ".jpg");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            out.compress(Bitmap.CompressFormat.JPEG, 95, fos);
            fos.flush();
        } finally {
            close(fos);
            out.recycle();
        }

        // 经纬度微幅随机：每张图各偏一次，幅度由用户设定
        double lat = cfg.latitude;
        double lon = cfg.longitude;
        if (cfg.gpsJitter && cfg.gpsJitterMeters > 0
                && !Double.isNaN(lat) && !Double.isNaN(lon)) {
            double[] j = GeoJitter.offset(lat, lon, cfg.gpsJitterMeters, new Random());
            lat = j[0];
            lon = j[1];
        }

        if (cfg.writeExif) {
            writeExif(tmp, ts, lat, lon);
        }

        Uri result = publish(ctx, tmp, fileName, ts);
        //noinspection ResultOfMethodCallIgnored
        tmp.delete();
        return result;
    }

    private static Uri publish(Context ctx, File tmp, String fileName, long ts) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver cr = ctx.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM);
            v.put(MediaStore.Images.Media.DATE_TAKEN, ts);
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri item = cr.insert(collection, v);
            if (item == null) {
                throw new IOException("无法写入相册");
            }
            OutputStream os = null;
            InputStream is = null;
            try {
                os = cr.openOutputStream(item);
                is = new FileInputStream(tmp);
                if (os == null) {
                    throw new IOException("无法写入相册");
                }
                copy(is, os);
            } finally {
                close(is);
                close(os);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(item, done, null, null);
            return item;
        }

        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("无法创建相册目录");
        }
        File dest = new File(dir, fileName);
        int n = 2;
        while (dest.exists()) {
            dest = new File(dir, stripExt(fileName) + "-" + n + ".jpg");
            n++;
        }
        InputStream is = null;
        OutputStream os = null;
        try {
            is = new FileInputStream(tmp);
            os = new FileOutputStream(dest);
            copy(is, os);
        } finally {
            close(is);
            close(os);
        }
        //noinspection ResultOfMethodCallIgnored
        dest.setLastModified(ts);
        MediaScannerConnection.scanFile(ctx, new String[]{dest.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
        return Uri.fromFile(dest);
    }

    static void writeExif(File file, long ts, double lat, double lon) {
        try {
            ExifInterface ex = new ExifInterface(file.getAbsolutePath());
            SimpleDateFormat dt = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US);
            String stamp = dt.format(new Date(ts));
            ex.setAttribute(ExifInterface.TAG_ORIENTATION, "1");
            ex.setAttribute(ExifInterface.TAG_DATETIME, stamp);
            ex.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, stamp);
            ex.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, stamp);

            if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
                ex.setAttribute(ExifInterface.TAG_GPS_LATITUDE, toDms(lat));
                ex.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, lat >= 0 ? "N" : "S");
                ex.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, toDms(lon));
                ex.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, lon >= 0 ? "E" : "W");
                ex.setAttribute(ExifInterface.TAG_GPS_DATESTAMP,
                        new SimpleDateFormat("yyyy:MM:dd", Locale.US).format(new Date(ts)));
                SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss", Locale.US);
                String[] p = hms.format(new Date(ts)).split(":");
                ex.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP,
                        Integer.parseInt(p[0]) + "/1," + Integer.parseInt(p[1]) + "/1," + Integer.parseInt(p[2]) + "/1");
                ex.setAttribute(ExifInterface.TAG_GPS_MAP_DATUM, "WGS-84");
                ex.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, "GPS");
            }
            ex.saveAttributes();
        } catch (Exception ignored) {
        }
    }

    /** 十进制度 → Exif 的 "度/1,分/1,秒/1000" 格式 */
    private static String toDms(double value) {
        double abs = Math.abs(value);
        int deg = (int) abs;
        double minF = (abs - deg) * 60.0;
        int min = (int) minF;
        double sec = (minF - min) * 60.0;
        return deg + "/1," + min + "/1," + Math.round(sec * 1000.0) + "/1000";
    }

    private static Bitmap decode(Context ctx, Uri uri, int maxSide) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        InputStream is = cr.openInputStream(uri);
        if (is == null) {
            throw new IOException("无法打开图片");
        }
        BitmapFactory.decodeStream(is, null, probe);
        close(is);

        int w = probe.outWidth;
        int h = probe.outHeight;
        if (w <= 0 || h <= 0) {
            throw new IOException("不是有效的图片");
        }
        int sample = 1;
        int longSide = Math.max(w, h);
        while (longSide / sample > maxSide) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        is = cr.openInputStream(uri);
        Bitmap bm = BitmapFactory.decodeStream(is, null, opts);
        close(is);
        if (bm == null) {
            throw new IOException("解码失败");
        }
        return applyOrientation(bm, readOrientation(ctx, uri));
    }

    private static int readOrientation(Context ctx, Uri uri) {
        InputStream is = null;
        try {
            is = ctx.getContentResolver().openInputStream(uri);
            ExifInterface ex = new ExifInterface(is);
            return ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception e) {
            return ExifInterface.ORIENTATION_NORMAL;
        } finally {
            close(is);
        }
    }

    private static Bitmap applyOrientation(Bitmap bm, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.postRotate(270);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.postScale(1, -1);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.postRotate(90);
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.postRotate(270);
                m.postScale(-1, 1);
                break;
            default:
                return bm;
        }
        try {
            Bitmap res = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            if (res != bm) {
                bm.recycle();
            }
            return res;
        } catch (Exception e) {
            return bm;
        }
    }

    private static String stripExt(String name) {
        if (name == null || name.length() == 0) {
            return "image";
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.replace("/", "_").replace("\\", "_");
    }

    private static void copy(InputStream is, OutputStream os) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = is.read(buf)) > 0) {
            os.write(buf, 0, n);
        }
        os.flush();
    }

    private static void close(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (Exception ignored) {
            }
        }
    }
}
