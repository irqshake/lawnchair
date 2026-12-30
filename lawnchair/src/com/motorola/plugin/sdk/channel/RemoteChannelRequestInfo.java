package com.motorola.plugin.sdk.channel;

import android.content.Intent;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;

public class RemoteChannelRequestInfo implements Parcelable {
    public static final Creator<RemoteChannelRequestInfo> CREATOR = new Creator<RemoteChannelRequestInfo>() {
        @Override
        public RemoteChannelRequestInfo createFromParcel(Parcel source) {
            return new RemoteChannelRequestInfo(source);
        }

        @Override
        public RemoteChannelRequestInfo[] newArray(int size) {
            return new RemoteChannelRequestInfo[size];
        }
    };

    public final Intent origIntent;
    public final ClientId callingClientId;
    public final ClientId pluginId;
    public final Bundle bundle;

    public RemoteChannelRequestInfo(Intent origIntent, ClientId callingClientId, ClientId pluginId, Bundle bundle) {
        this.origIntent = origIntent;
        this.callingClientId = callingClientId;
        this.pluginId = pluginId;
        this.bundle = bundle;
    }

    private RemoteChannelRequestInfo(Parcel source) {
        this.origIntent = source.readParcelable(Intent.class.getClassLoader());
        this.callingClientId = source.readParcelable(ClientId.class.getClassLoader());
        this.pluginId = source.readParcelable(ClientId.class.getClassLoader());
        this.bundle = source.readBundle(getClass().getClassLoader());
    }

    @Override
    public int describeContents() {
        return bundle.describeContents();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeParcelable(origIntent, flags);
        dest.writeParcelable(callingClientId, flags);
        dest.writeParcelable(pluginId, flags);
        dest.writeBundle(bundle);
    }
}
