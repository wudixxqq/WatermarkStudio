package android.content;

import android.content.res.AssetManager;

import java.util.HashMap;
import java.util.Map;

/** JVM 冒烟测试用的极简 Context 桩件（内置内存版 SharedPreferences） */
public class Context {

    public static final int MODE_PRIVATE = 0;

    private static final Map<String, MemoryPrefs> PREFS = new HashMap<>();

    public Context getApplicationContext() {
        return this;
    }

    public AssetManager getAssets() {
        return new AssetManager();
    }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        MemoryPrefs p = PREFS.get(name);
        if (p == null) {
            p = new MemoryPrefs();
            PREFS.put(name, p);
        }
        return p;
    }

    /** 测试辅助：清空所有命名空间 */
    public static void clearAllPrefs() {
        PREFS.clear();
    }

    private static final class MemoryPrefs implements SharedPreferences {
        private final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = data.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public java.util.Set<String> getStringSet(String key, java.util.Set<String> defValues) {
            Object v = data.get(key);
            return v instanceof java.util.Set ? (java.util.Set<String>) v : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            if (!data.containsKey(key)) {
                return defValue;
            }
            Object v = data.get(key);
            if (v instanceof Integer) {
                return (Integer) v;
            }
            throw new ClassCastException("Not an int: " + key);
        }

        @Override
        public long getLong(String key, long defValue) {
            if (!data.containsKey(key)) {
                return defValue;
            }
            Object v = data.get(key);
            if (v instanceof Long) {
                return (Long) v;
            }
            throw new ClassCastException("Not a long: " + key);
        }

        @Override
        public float getFloat(String key, float defValue) {
            if (!data.containsKey(key)) {
                return defValue;
            }
            Object v = data.get(key);
            if (v instanceof Float) {
                return (Float) v;
            }
            throw new ClassCastException("Not a float: " + key);
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            if (!data.containsKey(key)) {
                return defValue;
            }
            Object v = data.get(key);
            if (v instanceof Boolean) {
                return (Boolean) v;
            }
            throw new ClassCastException("Not a boolean: " + key);
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new MemoryEditor(data);
        }
    }

    private static final class MemoryEditor implements SharedPreferences.Editor {
        private final Map<String, Object> target;
        private final Map<String, Object> pending = new HashMap<>();
        private boolean clear = false;

        MemoryEditor(Map<String, Object> target) {
            this.target = target;
        }

        @Override
        public SharedPreferences.Editor putString(String key, String value) {
            pending.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putStringSet(String key, java.util.Set<String> values) {
            pending.put(key, values);
            return this;
        }

        @Override
        public SharedPreferences.Editor putInt(String key, int value) {
            pending.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putLong(String key, long value) {
            pending.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putFloat(String key, float value) {
            pending.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putBoolean(String key, boolean value) {
            pending.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor remove(String key) {
            pending.put(key, REMOVED);
            return this;
        }

        @Override
        public SharedPreferences.Editor clear() {
            clear = true;
            return this;
        }

        @Override
        public boolean commit() {
            apply();
            return true;
        }

        @Override
        public void apply() {
            if (clear) {
                target.clear();
            }
            for (Map.Entry<String, Object> e : pending.entrySet()) {
                if (e.getValue() == REMOVED) {
                    target.remove(e.getKey());
                } else {
                    target.put(e.getKey(), e.getValue());
                }
            }
        }

        private static final Object REMOVED = new Object();
    }
}
