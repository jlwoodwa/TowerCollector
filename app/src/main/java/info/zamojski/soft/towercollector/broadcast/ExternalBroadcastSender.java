/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package info.zamojski.soft.towercollector.broadcast;

import android.content.Intent;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.json.JSONException;

import java.util.List;

import static info.zamojski.soft.towercollector.PrivacyAccessIds.*;

import me.tianshili.annotationlib.DataTransmission;
import me.tianshili.annotationlib.collectionAttribute.EncryptionInTransit;
import me.tianshili.annotationlib.collectionAttribute.NotStoredInBackend;
import me.tianshili.annotationlib.collectionAttribute.OptionalCollection;
import me.tianshili.annotationlib.collectionAttribute.TransmittedOffDevice;
import me.tianshili.annotationlib.collectionAttribute.UserRequestDelete;
import me.tianshili.annotationlib.collectionAttribute.UserToUserEncryption;
import me.tianshili.annotationlib.sharingAttribute.SharedFor;
import me.tianshili.annotationlib.sharingAttribute.SharedWithThirdParty;

import info.zamojski.soft.towercollector.MyApplication;
import info.zamojski.soft.towercollector.events.MeasurementsCollectedEvent;
import info.zamojski.soft.towercollector.files.formatters.json.IJsonFormatter;
import info.zamojski.soft.towercollector.files.formatters.json.JsonBroadcastFormatter;
import info.zamojski.soft.towercollector.model.Measurement;
import timber.log.Timber;

public class ExternalBroadcastSender implements Runnable {

    private static final String MEASUREMENTS_COLLECTED_ACTION = "info.zamojski.soft.towercollector.MEASUREMENTS_COLLECTED";
    private static final String MEASUREMENTS_EXTRA_KEY = "measurements";

    private JsonBroadcastFormatter formatter;

    // The one deliberate non-bottom intent send in the app: measurement JSON broadcast to
    // external receivers. The temporary intent model bounds putExtra at bottom; the manual
    // @DataTransmission below discharges that bound (the checker accepts any label at a
    // @PutExtra call inside a Matcha-annotated method) -- sound because the action string is
    // app-external and nothing in this app registers a receiver for it (manually confirmed),
    // so the extra can't be read back into the app.
    @DataTransmission(
            accessId = {CollectorService_registerApi_ApproxLoc, CollectorService_NetMonsterListener_ApproxLoc,
                    CollectorService_LocationListener_PreciseLoc, CollectorService_telephonyTriple,
                    MobileUtils_Api17Probe_ApproxLoc, MobileUtils_NetMonsterProbe_ApproxLoc},
            collectionAttribute = {TransmittedOffDevice.False, OptionalCollection.False, NotStoredInBackend.False,
                    EncryptionInTransit.False, UserRequestDelete.False, UserToUserEncryption.False},
            sharingAttribute = {SharedWithThirdParty.True, SharedFor.AppFunctionality})
    private void sendMeasurementsCollectedBroadcast(Measurement measurement) {
        Timber.i("sendMeasurementsCollectedBroadcast(): Sending broadcast to external apps");
        if (formatter == null) {
            formatter = new JsonBroadcastFormatter();
        }
        try {
            String extra = formatter.format(measurement);
            // Send broadcast
            Intent intent = new Intent();
            intent.setAction(MEASUREMENTS_COLLECTED_ACTION);
            intent.putExtra(MEASUREMENTS_EXTRA_KEY, extra);
            MyApplication.getApplication().sendBroadcast(intent);
            Timber.d("sendMeasurementsCollectedBroadcast(): Broadcast %s", extra);
        } catch (JSONException ex) {
            Timber.e(ex, "sendMeasurementsCollectedBroadcast(): Failed to serialize list of measurements to JSON");
        }
    }

    @Subscribe(threadMode = ThreadMode.BACKGROUND)
    public void onEvent(MeasurementsCollectedEvent event) {
        sendMeasurementsCollectedBroadcast(event.getMeasurement());
    }

    @Override
    public void run() {
        start();
    }

    public void start() {
        EventBus.getDefault().register(this);
    }

    public void stop() {
        EventBus.getDefault().unregister(this);
    }
}
