package android.content;

import android.content.res.AssetManager;

/** JVM 冒烟测试用的极简 Context 桩件 */
public class Context {
    public Context getApplicationContext() {
        return this;
    }

    public AssetManager getAssets() {
        return new AssetManager();
    }
}
