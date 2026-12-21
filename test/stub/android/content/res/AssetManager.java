package android.content.res;

import java.io.IOException;
import java.io.InputStream;

/** JVM 冒烟测试用的极简 AssetManager 桩件 */
public class AssetManager {
    public InputStream open(String fileName) throws IOException {
        throw new IOException("stub");
    }
}
