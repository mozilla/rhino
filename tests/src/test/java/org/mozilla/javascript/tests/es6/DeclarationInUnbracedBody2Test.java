/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.drivers.LanguageVersion;
import org.mozilla.javascript.drivers.RhinoTest;
import org.mozilla.javascript.drivers.ScriptTestsBase;

/**
 * The complete suite for declarations in a loop or if statement without braces. The js file can
 * also run in a browser. See {@link DeclarationInUnbracedBodyTest} for smoke tests as separate
 * methods.
 */
@RhinoTest("testsrc/jstests/es6/declaration-in-unbraced-body.js")
@LanguageVersion(Context.VERSION_ES6)
public class DeclarationInUnbracedBody2Test extends ScriptTestsBase {}
