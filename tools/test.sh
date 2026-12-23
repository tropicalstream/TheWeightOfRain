#!/bin/bash
# Runs the tests and prints a short report.
cd "$(dirname "$0")/.."; ./gradlew --offline testDebugUnitTest -q "$@" > /tmp/rain_test.$$ 2>&1; grep -E "^e:" /tmp/rain_test.$$; rm -f /tmp/rain_test.$$
python3 - <<'PY'
import glob, xml.etree.ElementTree as E
for f in sorted(glob.glob('app/build/test-results/testDebugUnitTest/*.xml')):
    r = E.parse(f).getroot(); print(f"{r.get('name').split('.')[-1]}: {r.get('tests')} tests, {r.get('failures')} failed, {r.get('errors')} errors, {float(r.get('time')):.0f} s")
    for c in r.iter('testcase'):
        for x in list(c.iter('failure')) + list(c.iter('error')): print('  FAIL', c.get('name'), '|', (x.get('message') or '')[:1400])
PY
