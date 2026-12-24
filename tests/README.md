# Running tests

```
./gradlew test
```
Runs the MozillaSuiteTest, the Test262Suite if installed, and many other tests.
Results can be found in the various "...build/reports/tests" subdirectories of each module.

## Running the official ECMAScript Test Suite (test262)
The Rhino test source contains logic to additionally run the official [ECMAScript Test Suite](https://github.com/tc39/test262).
In order to do so, the test suite first needs to be fetched, by running the following commands:
```
git submodule init
git submodule update
```

After doing so, the `./gradlew test` command will also execute all tests that are part of the official ECMAScript Test Suite

As Rhino isn't 100% compliant with the latest ECMAScript standard, there is a mechanism to define which tests to run/skip,
through the [test262.json](testsrc/test262.json) file, the format of which is discussed in the [test262.json format](#test262json-format) section

## Windows: line endings (CRLF)

Some test262 cases (e.g. the `line-terminator-normalisation-*` tests) depend on the exact line
endings of the test files in the submodule. Git's CRLF conversion (`core.autocrlf=true`, which is
the system default on some Windows installations) rewrites the submodule checkout to CRLF and
corrupts those cases. The `Test262SuiteTest` detects this and fails with instructions, but to fix
it re-check out the submodule without CRLF conversion:

```
git -C tests/test262 config core.autocrlf false
git -C tests/test262 rm --cached -r .
git -C tests/test262 reset --hard
```

Note that the parent repository's `.gitattributes` (which pins `*.js` to LF) does not apply inside
the submodules, so this must be done per submodule. Setting `core.autocrlf=false` globally and
re-cloning the repository also works.

## Running a specific TestSuite
```
./gradlew test --tests org.mozilla.javascript.tests.Test262SuiteTest
```

## test262.json format
The [test262.json](testsrc/test262.json) file is used to specify which tests from the official ECMAScript Test Suite to include/exclude,
so that the test suite can pass even though Rhino is not yet 100% standards compliant

The file is JSON in which a trailing comma is allowed after the last member of an object or array. JS comments are not
supported, but comment text can be associated with a test using the `'comment'` property . It:
- lists the subfolders of the [test262](test262) folder to include or exclude when running tests
- lists the .js test files that are expected to fail per (sub)folder

The top-level object has a single `"tests"` member, which maps the top-level test262 folders (relative to `test262/test`) to
an entry for each. All the members of an entry are optional. The entry of a top-level folder can have `"excluded"`,
`"comment"` and its own `"tests"` member, which maps paths relative to that folder to entries. Those entries can have
`"fails"`, `"unsupported"`, `"comment"` and `"all"`.

**Basics**
```
{
    "tests": {
        "built-ins/Array": {                      <- include all the tests in the test262/built-ins/Array folder
            "tests": {
                "from/calling-from-valid-1-noStrict.js": {},   <- but expect that this test fails
            },
        },
    },
}
```
If `built-ins/Array/from/calling-from-valid-1-noStrict.js` indeed fails, it wont fail the test suite. If it passes, this will be logged while running the test suite

A top-level folder in which every test passes is listed with an empty entry (`"built-ins/Boolean": {},`) so that it is still run.

**Skipping entire folders**
```
"built-ins/decodeURI": {"excluded": true},
```
Top-level folders can be marked with `"excluded": true` to skip the folder entirely, for example because it contains all tests for a feature not yet supported by Rhino or because running the tests take a long time.
Any files listed for a skipped folder will be skipped as well.

**Expecting all files in a (sub)folder to fail**
```
"built-ins/Array": {
    "tests": {
        "prototype/flatMap": {"all": true},
    },
},
```
If all files directly in a subfolder below a top-level folder are expected to fail, instead of listing all files explicitly, the
path of the folder can be listed under the top-level folder with `"all": true`. Files in folders below that one are not
covered, and have to be listed on their own.

**Failing modes**
```
"prototype/at/x.js": {"fails": "non-strict"},
```
The `"fails"` member says in which modes the test fails: `strict`, `non-strict`, one of the run modes (`interpreted`,
`interpretedV2`, `compiled`, `debugger`, `debuggerV2`), a run mode with `-strict` or `-non-strict` appended, or several of
these separated by commas. Without it a test fails in every mode. The information is written when the file is
regenerated, but the test suite only checks that the test fails in some mode.

**Unsupported features**
```
"prototype/at/y.js": {"unsupported": ["class"]},
```
Tests that need a feature that Rhino does not support (see `UNSUPPORTED_FEATURES` in `Test262SuiteTest`), or that are
module or async tests, are not run. They are listed with the features that make them unsupported.

**Comments**
```
"prototype/push/S15.4.4.7_A2_T2.js": {"comment": "incorrect length handling"},
```
Any entry can have a `"comment"`, which is kept when the file is regenerated.

Neither counts nor percentages of failing tests are stored in the file. Entries are sorted with subfolders first,
then alphabetically ignoring case, so that regenerating the file gives small diffs.

## Updating the test262.json file
While the [test262.json](testsrc/test262.json) file could be manually updated, the tooling also comes with a mechanism to
(re)generate the file based on the current revision of the test262 submodule and the results of running
the Test262SuiteTest in both interpreted and compiled mode, and with strict mode on and off.

(Note that the logic to build and organize regenerating this file seems dependent on Java version, so it
must be run with Java 17, as selected by `RHINO_TEST_JAVA_VERSION`.)

```
RHINO_TEST_JAVA_VERSION=17 ./gradlew test --tests org.mozilla.javascript.tests.Test262SuiteTest --rerun-tasks -DupdateTest262properties [-Dtest262properties=testsrc/myOwn.json]
```
The file generation can be parameterized to affect the output:
- rollup: include only a single `"all": true` entry for a subfolder that contains only failing tests
- unsupported: include files containing tests for unsupported features

These defaults can be overridden by specifying a value for the `updateTest262properties` parameter:
- all: rollup and unsupported both true (default)
- none: rollup and unsupported both false
- [rollup][unsupported]: the ones included will be true

Note: the tests must actually run for the file to be updated. If gradle determines that nothing has
changed since the last time the `test` command was run, it won't run the tests. The `--rerun-tasks` argument forces
gradle to run all tests 

## Test262 pass/fail statistics
`Test262Stats` prints a markdown table of the total, passing and failing tests (and the passing percentage) for each
top-level group in [test262.json](testsrc/test262.json), with totals at the bottom:
```
./gradlew -q :tests:test262Stats
```
The totals come from the files in the test262 submodule. Excluded groups and tests skipped for unsupported features count
as failing.

## Converting from and to the old test262.properties format
The configuration used to be a Java `.properties`-style file. For maintaining forks and backporting changes made against
that format, `Test262ConfigConverter` converts in either direction, chosen by the extension of the input file:
```
./gradlew :tests:convertTest262Config -PconfigIn=old/test262.properties -PconfigOut=testsrc/test262.json
./gradlew :tests:convertTest262Config -PconfigIn=testsrc/test262.json -PconfigOut=/tmp/test262.properties
```
Relative paths are taken from the root of the repository. The counts and percentages of the old format are dropped when
converting, and not written when converting back (the old loader treated them as optional).

## Running the tests from the official ECMAScript Test Suite (test262) in debug mode

You can run the tests in debug mode by setting the `runTest262Debug` property. By default this disables running the tests outside the debugger, but that can be overridden by setting `runTest262NonDebug`. For example the following will run the tests in debugger mode:
```
./gradlew test --tests org.mozilla.javascript.tests.Test262SuiteTest -DrunTest262Debug
```
and this will run the tests in all modes
```
./gradlew test --tests org.mozilla.javascript.tests.Test262SuiteTest -DrunTest262Debug -DrunTest262NonDebug
```

## Running specific tests from the official ECMAScript Test Suite (test262)
The default setup for running the test262 test suite is defined in [test262.json](testsrc/test262.json).

Another configuration file to use can be specified using the `test262properties` commandline property
```
./gradlew test --tests org.mozilla.javascript.tests.Test262SuiteTest -Dtest262properties=testsrc/myOwn.json
```
This allows the creation of a custom configuration file containing for example just the tests for one specific feature
being implemented, which allows for (quickly) running just the tests for that specific feature
