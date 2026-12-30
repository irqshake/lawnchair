package com.motorola.plugin.sdk.channel;

import android.net.Uri;

public interface IDataSetChangedRegistry {
    void register(IDataSetChangedCallback callback, Uri... uris);

    void unregister(IDataSetChangedCallback callback, Uri... uris);
}
