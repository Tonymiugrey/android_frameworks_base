package org.smartisan.r1.shellspike;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.Display;
import android.view.LayoutInflater;

/** Shell package assets, legacy SystemUI identity. Never grants or changes permissions. */
final class ShellProcessContext extends ContextWrapper {
    private final Context assets;
    private final ClassLoader codeLoader;
    private LayoutInflater inflater;

    ShellProcessContext(Context identity, Context assets, ClassLoader codeLoader) {
        super(identity);
        this.assets = assets;
        this.codeLoader = codeLoader;
    }

    @Override public Resources getResources() { return assets.getResources(); }
    @Override public AssetManager getAssets() { return assets.getAssets(); }
    @Override public Resources.Theme getTheme() { return assets.getTheme(); }
    @Override public ClassLoader getClassLoader() { return codeLoader; }
    // IPC identity, package/op names, attribution, UID and manager lookup stay with the base.
    @Override public Object getSystemService(String name) {
        if (!LAYOUT_INFLATER_SERVICE.equals(name)) return super.getSystemService(name);
        if (inflater == null) inflater = LayoutInflater.from(assets).cloneInContext(this);
        return inflater;
    }
    @Override public Context createConfigurationContext(Configuration config) {
        return new ShellProcessContext(getBaseContext().createConfigurationContext(config),
                assets.createConfigurationContext(config), codeLoader);
    }
    @Override public Context createContextAsUser(UserHandle user, int flags) {
        return new ShellProcessContext(getBaseContext().createContextAsUser(user, flags),
                assets.createContextAsUser(user, 0), codeLoader);
    }
    @Override public Context createWindowContext(int type, Bundle options) {
        return window(getBaseContext().createWindowContext(type, options), assets);
    }
    @Override public Context createWindowContext(Display display, int type, Bundle options) {
        return window(getBaseContext().createWindowContext(display, type, options),
                assets.createDisplayContext(display));
    }
    private Context window(Context ownerWindow, Context displayAssets) {
        // One window association with the legacy identity. Only seed the resource configuration
        // from that window; do not create a second window token in the resource package.
        return new ShellProcessContext(ownerWindow, displayAssets.createConfigurationContext(
                ownerWindow.getResources().getConfiguration()), codeLoader);
    }
    @Override public Context createDisplayContext(Display display) {
        return new ShellProcessContext(getBaseContext().createDisplayContext(display),
                assets.createDisplayContext(display), codeLoader);
    }
}
