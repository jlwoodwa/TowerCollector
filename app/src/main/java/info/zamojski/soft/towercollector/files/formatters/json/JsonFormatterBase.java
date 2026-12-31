/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package info.zamojski.soft.towercollector.files.formatters.json;

import java.math.BigDecimal;
import java.util.Locale;

import org.checkerframework.checker.PNL.qual.PolyLabel;

public abstract class JsonFormatterBase {
    protected static final Locale LOCALE = Locale.ENGLISH;

    private static final int COORDS_PRECISION = 12;
    private static final int GPS_VALUE_PRECISION = 2;
    private static final int ROUNDING_METHOD = BigDecimal.ROUND_HALF_EVEN;

    protected @PolyLabel double formatCoordinate(@PolyLabel double value) {
        return new BigDecimal(value).setScale(COORDS_PRECISION, ROUNDING_METHOD).doubleValue();
    }

    protected @PolyLabel double formatGpsValue(@PolyLabel double value) {
        return new BigDecimal(value).setScale(GPS_VALUE_PRECISION, ROUNDING_METHOD).doubleValue();
    }
}
