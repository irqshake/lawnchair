package com.motorola.plugin.sdk.channel;

import android.os.Parcel;
import android.os.Parcelable;

public class ClientId implements Parcelable {
    public static final Creator<ClientId> CREATOR = new Creator<ClientId>() {
        @Override
        public ClientId createFromParcel(Parcel source) {
            return new ClientId(source);
        }

        @Override
        public ClientId[] newArray(int size) {
            return new ClientId[size];
        }
    };

    public final String packageName;
    public final String uniqueId;

    public ClientId(String packageName, String uniqueId) {
        this.packageName = packageName;
        this.uniqueId = uniqueId;
    }

    public ClientId(Parcel source) {
        this.packageName = source.readString();
        this.uniqueId = source.readString();
    }

    public ClientId copy() {
        return new ClientId(packageName, uniqueId);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(packageName);
        dest.writeString(uniqueId);
    }

    @Override
    public String toString() {
        return "Identity:" + uniqueId + "|" + packageName;
    }
}
