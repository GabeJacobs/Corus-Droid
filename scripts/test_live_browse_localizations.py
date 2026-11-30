#!/usr/bin/env python3
"""Audit the actual resources referenced by Live browse and its setlist header."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET
root = Path(__file__).resolve().parents[1]
main = root / 'app/src/main'
strings = (main / 'java/fm/corus/android/localization/CorusStrings.kt').read_text()
mapping = dict(re.findall(r'val (\w+): Int = R.string.(\w+)', strings))
source = '\n'.join((main / 'java/fm/corus/android/ui/screens/live' / name).read_text()
                   for name in ('LiveBrowse.kt', 'LiveBrowseSetlistHeader.kt'))
keys = set(re.findall(r'R.string.(\w+)', source))
keys.update(mapping[k] for k in re.findall(r'CorusStrings.(\w+)', source))
for locale in ('values', 'values-pt-rBR', 'values-de', 'values-es', 'values-fr', 'values-it', 'values-ja', 'values-ko', 'values-b+zh+Hans'):
    actual = {}
    for file in (main / 'res' / locale).glob('*.xml'):
        for item in ET.parse(file).getroot().findall('string'):
            actual[item.attrib['name']] = ''.join(item.itertext()).strip()
    missing = {key for key in keys if not actual.get(key)}
    assert not missing, (locale, missing)
print(f'PASS: all {len(keys)} browse/setlist resource keys have translations in all nine Android languages')
