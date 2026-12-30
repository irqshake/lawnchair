package com.motorola.plugin.sdk.channel;

import android.os.Bundle;

import java.util.List;

public interface IDataSetChangedCallback {
    void onDataSetChanged(List<?> dataSet, Bundle extra);

    default void onReceivedExtraData(Bundle extra) {
    }
}
