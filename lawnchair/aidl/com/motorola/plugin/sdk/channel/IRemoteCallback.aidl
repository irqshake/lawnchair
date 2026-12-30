package com.motorola.plugin.sdk.channel;

import android.os.Bundle;

interface IRemoteCallback {
    void sendResult(in Bundle result);
}
