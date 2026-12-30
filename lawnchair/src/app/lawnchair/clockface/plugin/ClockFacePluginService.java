package app.lawnchair.clockface.plugin;

import android.os.Bundle;

import com.motorola.plugin.sdk.annotations.Requires;
import com.motorola.plugin.sdk.channel.RemoteChannelRequestInfo;
import com.motorola.plugin.sdk.channel.RemoteService;

/**
 * Satisfies the Motorola remote plugin binding protocol. The clock-face UI lives in SystemUI
 * (loaded from this APK); this service only needs to answer channel requests.
 */
@Requires(target = RemoteService.class, version = 0xc1d)
public class ClockFacePluginService extends RemoteService {
    @Override
    public void onRemoteRequest(RemoteChannelRequestInfo info,
            RemoteAppResolutionCallback callback) {
        callback.onReplyToRemoteApp(new Bundle());
    }
}
