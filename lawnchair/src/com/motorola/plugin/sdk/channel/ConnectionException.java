package com.motorola.plugin.sdk.channel;

import android.os.RemoteException;

public class ConnectionException extends RemoteException {
    public static final int FAILURE_BIND = 1;
    public static final int FAILURE_CALL = 2;
    public static final int FAILURE_BIG_DATA = 3;

    public final int failure;

    public ConnectionException(int failure, String message) {
        super(message);
        this.failure = failure;
    }
}
