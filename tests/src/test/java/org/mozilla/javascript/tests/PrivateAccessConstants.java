/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

/**
 * Interfaces with constants, implemented by {@link PrivateAccessClass} to test access to inherited
 * interface fields in {@code FEATURE_ENHANCED_JAVA_ACCESS} mode.
 */
public interface PrivateAccessConstants extends ParentConstants {
    int INTERFACE_CONSTANT = 7;
}

interface ParentConstants {
    int PARENT_INTERFACE_CONSTANT = 8;
}
