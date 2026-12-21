package com.zaka.watermark;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Locale;

/** 读当前位置 + 反查地名 */
public class LocationHelper {

    public interface Callback {
        void onResult(double lat, double lon, String address);

        void onError(String message);
    }

    public static boolean hasPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public static void request(final Activity act, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Location loc = locate(act);
                if (loc == null) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onError("没拿到定位信号。到空旷点的地方、打开手机定位再试一次，或者直接手填地名。");
                        }
                    });
                    return;
                }
                final String name = reverseGeocode(act, loc.getLatitude(), loc.getLongitude());
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(loc.getLatitude(), loc.getLongitude(), name);
                    }
                });
            }
        }, "loc-fetch").start();
    }

    private static Location locate(Context ctx) {
        LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            return null;
        }
        Location best = null;
        try {
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l == null) {
                    continue;
                }
                if (best == null || l.getTime() > best.getTime()) {
                    best = l;
                }
            }
        } catch (SecurityException ignored) {
        }
        boolean fresh = best != null && System.currentTimeMillis() - best.getTime() < 5 * 60 * 1000L;
        if (fresh) {
            return best;
        }
        // 尝试要一次新定位
        Location newer = requestFresh(ctx, lm);
        if (newer != null) {
            return newer;
        }
        return best;
    }

    private static Location requestFresh(Context ctx, LocationManager lm) {
        String provider = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
        if (Build.VERSION.SDK_INT >= 30) {
            Location viaApi = getCurrent(lm, provider);
            if (viaApi == null) {
                viaApi = getCurrent(lm, LocationManager.NETWORK_PROVIDER);
            }
            if (viaApi != null) {
                return viaApi;
            }
        }
        final Location[] holder = new Location[1];
        final Object lock = new Object();
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                synchronized (lock) {
                    holder[0] = location;
                    lock.notifyAll();
                }
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(String provider) {
            }

            @Override
            public void onProviderDisabled(String provider) {
            }
        };
        try {
            lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
            synchronized (lock) {
                if (holder[0] == null) {
                    lock.wait(7000);
                }
            }
            lm.removeUpdates(listener);
        } catch (Exception ignored) {
        }
        return holder[0];
    }

    private static Location getCurrent(LocationManager lm, String provider) {
        if (Build.VERSION.SDK_INT < 30) {
            return null;
        }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final Location[] holder = new Location[1];
        try {
            CancellationSignal cs = new CancellationSignal();
            java.util.concurrent.Executor exec = new java.util.concurrent.Executor() {
                @Override
                public void execute(Runnable r) {
                    new Handler(Looper.getMainLooper()).post(r);
                }
            };
            lm.getCurrentLocation(provider, cs, exec, new java.util.function.Consumer<Location>() {
                @Override
                public void accept(Location location) {
                    holder[0] = location;
                    latch.countDown();
                }
            });
            latch.await(7, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        return holder[0];
    }

    private static String reverseGeocode(Context ctx, double lat, double lon) {
        try {
            Geocoder g = new Geocoder(ctx, Locale.CHINA);
            List<Address> list = g.getFromLocation(lat, lon, 1);
            if (list != null && !list.isEmpty()) {
                Address a = list.get(0);
                StringBuilder sb = new StringBuilder();
                append(sb, a.getAdminArea());
                append(sb, a.getLocality());
                append(sb, a.getSubLocality());
                String street = a.getThoroughfare();
                String num = a.getSubThoroughfare();
                if (street != null) {
                    append(sb, num == null ? street : street + num);
                }
                if (sb.length() == 0) {
                    String feature = a.getFeatureName();
                    if (feature != null) {
                        append(sb, feature);
                    }
                }
                if (sb.length() > 0) {
                    return sb.toString();
                }
            }
        } catch (Exception ignored) {
        }
        return String.format(Locale.US, "%.5f, %.5f", lat, lon);
    }

    private static void append(StringBuilder sb, String s) {
        if (s == null || s.trim().length() == 0) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(' ');
        }
        sb.append(s.trim());
    }
}
