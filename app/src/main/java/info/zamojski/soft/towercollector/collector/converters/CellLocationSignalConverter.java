/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package info.zamojski.soft.towercollector.collector.converters;

import java.lang.reflect.Method;

import org.checkerframework.checker.PNL.qual.Label;
import org.checkerframework.checker.PNL.qual.Sink;
import org.checkerframework.checker.PNL.qual.Source;
import org.checkerframework.checker.PNL.qual.Top;

import info.zamojski.soft.towercollector.enums.NetworkGroup;
import info.zamojski.soft.towercollector.model.Cell;
import info.zamojski.soft.towercollector.utils.UnitConverter;
import timber.log.Timber;

import android.os.Build;
import android.telephony.NeighboringCellInfo;
import android.telephony.SignalStrength;

public class CellLocationSignalConverter {

    private Method lteDbmMethod;
    private Method lteSignalStrengthMethod;
    private Method wcdmaRscpMethod;
    private Method wcdmaEcioMethod;

    // http://www.truiton.com/2014/08/android-onsignalstrengthschanged-lte-strength-measurement/
    public void update(Cell cell, SignalStrength signal) {
        if (signal.isGsm()) {
            int asu = signal.getGsmSignalStrength();// asu
            updateGsm(cell, asu);
        } else {
            int dbm = signal.getCdmaDbm();// rssi
            updateCdma(cell, dbm);
        }
        // try to convert if lte network or network being reported as GSM is in fact WCDMA
        if (cell.getAsu() == Cell.UNKNOWN_SIGNAL || cell.getAsu() == 0) {
            try {
                Method rscpMethod = getWcdmaRscpMethod();
                int rscp = castSignalInt(rscpMethod.invoke(signal));// rscp
                Method ecioMethod = getWcdmaEcioMethod();
                int ecio = castSignalInt(ecioMethod.invoke(signal));// ecio
                int rssi = rscp - ecio;// rssi
                updateGsm(cell, rssi);
            } catch (Exception ex) {
                Timber.w(ex, "update(): Cannot read WCDMA signal strength from RSCP/ECIO: %s", signal);
            }
        }
        // try to convert if lte network or network being reported as GSM is in fact LTE
        if (cell.getAsu() == Cell.UNKNOWN_SIGNAL || cell.getAsu() == 0) {
            try {
                Method dbmMethod = getLteDbmMethod();
                int dbm = castSignalInt(dbmMethod.invoke(signal));// rsrp
                dbm = fixLteRsrpOnSamsung(dbm);
                updateLte(cell, dbm);
            } catch (Exception ex) {
                Timber.w(ex, "update(): Cannot read LTE signal strength from RSRP: %s", signal);
            }
        }
        if (cell.getAsu() == Cell.UNKNOWN_SIGNAL || cell.getAsu() == 0) {
            try {
                Method strengthMethod = getLteSignalStrengthMethod();
                int asu = castSignalInt(strengthMethod.invoke(signal));// asu
                updateLte(cell, asu);
            } catch (Exception ex) {
                Timber.w(ex, "update(): Cannot read LTE signal strength from ASU: %s", signal);
            }
        }
    }

    public void update(Cell cell, int asu) {
        if (cell.getNetworkType() == NetworkGroup.Gsm || cell.getNetworkType() == NetworkGroup.Wcdma) {
            if (asu < 0) {
                // NOTE: some devices return ASU but some RSSI
                asu = UnitConverter.convertGsmDbmToAsu(asu);
            }
            updateGsm(cell, asu);
            return;
        }
        // no way to detect lte so clear current
        Timber.d("update(): Clearing signal strength");
        updateGsm(cell, Cell.UNKNOWN_SIGNAL);
    }

    private void updateGsm(Cell cell, int asu) {
        Timber.d("update(): Updating GSM signal strength = %s", asu);
        if (asu == NeighboringCellInfo.UNKNOWN_RSSI)
            asu = Cell.UNKNOWN_SIGNAL;
        // NOTE: for GSM asu is always positive but RSSI negative
        if (asu >= 0)
            cell.setGsmLocationSignal(asu, UnitConverter.convertGsmAsuToDbm(asu));
        else
            cell.setGsmLocationSignal(UnitConverter.convertGsmDbmToAsu(asu), asu);
    }

    private void updateCdma(Cell cell, int dbm) {
        Timber.d("update(): Updating CDMA signal strength = %s", dbm);
        cell.setCdmaLocationSignal(UnitConverter.convertCdmaDbmToAsu(dbm), dbm);
    }

    private void updateLte(Cell cell, int dbm) {
        Timber.d("update(): Updating LTE signal strength = %s", dbm);
        if (dbm == NeighboringCellInfo.UNKNOWN_RSSI)
            dbm = Cell.UNKNOWN_SIGNAL;
        // NOTE: for LTE asu is always positive but RSRP negative
        if (dbm >= 0)
            cell.setGsmLocationSignal(dbm, UnitConverter.convertLteAsuToDbm(dbm));
        else
            cell.setGsmLocationSignal(UnitConverter.convertLteDbmToAsu(dbm), dbm);
    }

    private Method getLteDbmMethod() throws NoSuchMethodException {
        if (lteDbmMethod == null) {
            //getwcdmarscp
            lteDbmMethod = SignalStrength.class.getMethod("getLteDbm", new Class<?>[0]);
        }
        return lteDbmMethod;
    }

    private Method getLteSignalStrengthMethod() throws NoSuchMethodException {
        if (lteSignalStrengthMethod == null) {
            lteSignalStrengthMethod = SignalStrength.class.getMethod("getLteSignalStrength", new Class<?>[0]);
        }
        return lteSignalStrengthMethod;
    }

    public Method getWcdmaRscpMethod() throws NoSuchMethodException {
        if (wcdmaRscpMethod == null) {
            wcdmaRscpMethod = SignalStrength.class.getMethod("getWcdmaRscp", new Class<?>[0]);
        }
        return wcdmaRscpMethod;
    }

    public Method getWcdmaEcioMethod() throws NoSuchMethodException {
        if (wcdmaEcioMethod == null) {
            wcdmaEcioMethod = SignalStrength.class.getMethod("getWcdmaEcio", new Class<?>[0]);
        }
        return wcdmaEcioMethod;
    }

    // Trusted boundary. Method.invoke()'s result is @Top (java/lang/reflect/Method.astub) because
    // the callee is not statically known, so without --resolve-reflection the label is asserted
    // here instead of derived. The reflected targets are the hidden SignalStrength getters
    // (getWcdmaRscp/getWcdmaEcio/getLteDbm/getLteSignalStrength). The label is the one
    // --resolve-reflection --shim derives for this method (commit 58bd115, which dropped the
    // previous hand assertion once that run was validated). Required under the
    // qualifier-parameterized SQLite stubs: unasserted, these @Top values are stored in the
    // measurements database, which no longer discards the label of what is written into it.
    // Same pattern as CollectorService#castNeighboringCellInfo.
    @SuppressWarnings({"unchecked", "cast.unsafe", "return", "return.type.incompatible",
                       "assignment", "assignment.type.incompatible"})
    private static @Label(sources = {Source.Approximate_location, Source.Precise_location}, sinks = {Sink.Ephemerally_processed, Sink.User_to_user_encrypted, Sink.Encrypted_in_transit, Sink.User_can_request_deletion, Sink.Sh_for_legal_reasons, Sink.Sh_initiated_by_user, Sink.Sh_only_with_consent, Sink.Only_transfer_anonymous_data, Sink.Sh_with_service_providers, Sink.Collected_App_functionality, Sink.Collected_Analytics, Sink.Collected_Developer_communications, Sink.Collected_Advertising_or_marketing, Sink.Collected_Security_and_compliance, Sink.Collected_Personalization, Sink.Collected_Account_management, Sink.Shared_App_functionality, Sink.Shared_Analytics, Sink.Shared_Developer_communications, Sink.Shared_Advertising_or_marketing, Sink.Shared_Security_and_compliance, Sink.Shared_Personalization, Sink.Shared_Account_management, Sink.Shared_with_service_providers}) int castSignalInt(@Top Object reflectiveResult) {
        return (Integer) reflectiveResult;
    }

    private int fixLteRsrpOnSamsung(int rsrp) {
        // Hack for Samsung phones which report positive dBm with too large value
        if (rsrp >= -1 && "samsung".equalsIgnoreCase(Build.MANUFACTURER)) {
            rsrp /= -10;
            if (rsrp < -140 || rsrp > -40) {
                rsrp = Cell.UNKNOWN_SIGNAL;
            }
        }
        return rsrp;
    }
}
