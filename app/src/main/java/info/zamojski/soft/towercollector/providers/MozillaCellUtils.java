/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package info.zamojski.soft.towercollector.providers;

import info.zamojski.soft.towercollector.enums.NetworkGroup;

import org.checkerframework.checker.PNL.qual.PolyLabel;

public class MozillaCellUtils implements ICellUtils {
    @Override
    public @PolyLabel String getSystemType(@PolyLabel NetworkGroup networkType) {
        switch (networkType) {
            case Gsm:
                return "gsm";
            case Wcdma:
                return "wcdma";
            case Lte:
                return "lte";
            case Nr:
                return "nr";
            case Tdscdma:
            case Cdma:
            case Unknown:
            default:
                return "";
        }
    }
}
