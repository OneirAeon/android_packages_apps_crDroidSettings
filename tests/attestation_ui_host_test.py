#!/usr/bin/env python3
"""Host checks only: no Android compilation, SAF provider or fragment lifecycle run."""
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'src/com/crdroid/settings/fragments/misc'
SETTINGS = ROOT.parent / 'Settings'
ANDROID = '{http://schemas.android.com/apk/res/android}'


def run(*args):
    subprocess.run(args, check=True)


english = ET.parse(ROOT / 'res/values/oa_attestation_strings.xml').getroot()
indonesian = ET.parse(ROOT / 'res/values-in/oa_attestation_strings.xml').getroot()
translated = {node.attrib['name'] for node in english if node.get('translatable') != 'false'}
assert translated == {node.attrib['name'] for node in indonesian}
new_names = {node.attrib['name'] for node in english}
for name in new_names:
    matches = []
    for res in (ROOT / 'res/values', SETTINGS / 'res/values'):
        for path in res.glob('*.xml'):
            matches.extend((path, node.tag) for node in ET.parse(path).getroot()
                           if node.get('name') == name)
    assert len(matches) == 1, (name, matches)
arrays = {node.attrib['name']: node for node in english if node.tag == 'string-array'}
assert len(arrays['oa_ts_modes']) == len(arrays['oa_ts_mode_values']) == 5
id_arrays = {node.attrib['name']: node for node in indonesian if node.tag == 'string-array'}
assert len(id_arrays['oa_ts_modes']) == 5
assert [node.text for node in arrays['oa_ts_mode_values']] == ['auto', '?', '!', '-', 'remove']
gateway = (SETTINGS / 'src/com/android/settings/core/gateway/SettingsGateway.java').read_text()
misc = ET.parse(ROOT / 'res/xml/crdroid_settings_misc.xml').getroot()
for fragment in ('PlayIntegritySettings', 'TrickyStoreSettings', 'GamePropsSettings'):
    fqcn = 'com.crdroid.settings.fragments.misc.' + fragment
    assert fqcn in gateway
    assert any(node.get(ANDROID + 'fragment') == fqcn for node in misc)
assert not any(node.get(ANDROID + 'key') == 'persist.sys.pixelprops.pi' for node in misc)
for file in ('oa_pif_settings.xml', 'oa_ts_settings.xml', 'oa_gameprops_settings.xml', 'crdroid_settings_misc.xml'):
    tree = ET.parse(ROOT / 'res/xml' / file)
    keys = [node.get(ANDROID + 'key') for node in tree.iter() if node.get(ANDROID + 'key')]
    assert len(keys) == len(set(keys)), file
    for node in tree.iter():
        if node.tag in ('SwitchPreferenceCompat', 'ListPreference'):
            assert node.get(ANDROID + 'persistent') == 'false', file
        for value in node.attrib.values():
            if value.startswith('@string/oa_') or value.startswith('@array/oa_'):
                assert value.split('/', 1)[1] in new_names, value
flags = {'spoofBuild', 'spoofProps', 'spoofProvider', 'spoofSignature',
         'spoofVendingBuild', 'spoofVendingSdk'}
pif_tree = ET.parse(ROOT / 'res/xml/oa_pif_settings.xml')
assert flags <= {node.get(ANDROID + 'key') for node in pif_tree.iter()}
base = ROOT.parents[2] / 'frameworks/base'
engine = (base / 'core/java/android/security/pif/PlayIntegritySpoofService.java').read_text()
assert all('case "' + flag + '":' in engine for flag in flags)
assert 'setSaveEnabled(false)' in (SOURCE / 'AttestationSettings.java').read_text()
assert 'result.get(30, TimeUnit.SECONDS)' in (SOURCE / 'PlayIntegritySettings.java').read_text()
print('PASS XML, EN/ID parity, new resource uniqueness, mode arrays, gateway and transient preferences')

# Structural regression guards, not executable Android lifecycle coverage.
common = (SOURCE / 'AttestationSettings.java').read_text()
ts = (SOURCE / 'TrickyStoreSettings.java').read_text()
pif = (SOURCE / 'PlayIntegritySettings.java').read_text()
export = common[common.index('if (request == EXPORT_TARGETS)'):common.index('} else if (kind != null)')]
assert 'ActivityManager.getService().getAttestationConfig()' in export
assert 'mConfig.getString' not in export
editor = common[common.index('protected void edit('):common.index('protected void pick(')]
assert editor.index('setAttestationConfig(kind, value)') < editor.index('input.setText("")')
assert 'true, () -> {' in editor and 'editor.dismiss();' in editor
submission = editor[editor.index('Runnable saveInput'):editor.index('if (value.trim()')]
assert submission.index('if (mBusy || mDestroyed) return;') < submission.index('work(')
for control in ('input', 'editor.getButton(AlertDialog.BUTTON_POSITIVE)'):
    assert submission.index(control + '.setEnabled(false)') < submission.index('work(')
    assert control + '.setEnabled(true)' in submission
failure = common[common.index('if (error) {'):common.index('} else {', common.index('if (error) {'))]
assert failure.index('rejected.run();') < failure.index('if (notify) refresh();')
assert 'for (AlertDialog dialog :' in common and 'mDialogs.add(dialog)' in common
assert 'ListPreference' not in ts
assert 'chooseMode(apps.get(which).packageName)' in ts and 'chooseMode(pkg)' in ts
assert 'else if (next.equals("remove"))' in ts
assert 'new AlertDialog.Builder' in ts and ').show()' not in ts
assert 'getDuckRkpState()' in ts
assert 'findPreference("ts_rkp_enabled").setEnabled(available)' in ts
assert 'profile.put(FLAGS[i], DEFAULTS[i])' in pif
assert 'profile.remove(flag)' not in pif
gp = (SOURCE / 'GamePropsSettings.java').read_text()
assert 'pick("gameprops_config")' in gp and 'edit("gameprops_config"' in gp
assert 'save("gameprops_config", "")' in gp
assert 'mConfig.getString("gameprops_config", "")' in gp
print('PASS source guards for export freshness, editor retention/submission locking/failure recovery, tracked dialogs, target modes and reset defaults')

with tempfile.TemporaryDirectory(prefix='attestation-ui-test-') as tmp:
    tmp = Path(tmp)
    parser = tmp / 'ParseJava.java'
    parser.write_text('''import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.util.*;
public class ParseJava {
 public static void main(String[] args) throws Exception {
  var compiler = ToolProvider.getSystemJavaCompiler();
  var diagnostics = new DiagnosticCollector<JavaFileObject>();
  try (var files = compiler.getStandardFileManager(diagnostics, null, null)) {
   var task = (JavacTask) compiler.getTask(null, files, diagnostics,
       List.of("-proc:none"), null, files.getJavaFileObjects(args));
   task.parse();
   for (var d : diagnostics.getDiagnostics()) {
    if (d.getKind() == Diagnostic.Kind.ERROR) throw new AssertionError(d.toString());
   }
  }
 }
}''')
    run('javac', '-d', str(tmp), str(parser))
    sources = [SOURCE / (name + '.java') for name in
               ('AttestationFile', 'AttestationSettings', 'PlayIntegritySettings', 'TrickyStoreSettings', 'GamePropsSettings')]
    run('java', '-cp', str(tmp), 'ParseJava', *map(str, sources))
    test = tmp / 'AttestationFileTest.java'
    test.write_text('''package com.crdroid.settings.fragments.misc;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class AttestationFileTest {
 static int count;
 static void check(boolean result) { if (!result) throw new AssertionError(); count++; }
 static String read(byte[] value, int limit) throws IOException {
  return AttestationFile.read(new ByteArrayInputStream(value), limit);
 }
 static void rejects(byte[] value, int limit) throws Exception {
  try { read(value, limit); throw new AssertionError("accepted invalid input"); }
  catch (IOException expected) { count++; }
 }
 public static void main(String[] args) throws Exception {
  check(read(new byte[0], 2).isEmpty());
  check(read("ab".getBytes(StandardCharsets.UTF_8), 2).equals("ab"));
  check(read("é".getBytes(StandardCharsets.UTF_8), 2).equals("é"));
  rejects("abc".getBytes(StandardCharsets.UTF_8), 2);
  rejects("é".getBytes(StandardCharsets.UTF_8), 1);
  rejects(new byte[]{(byte)0xc3}, 2);
  rejects(new byte[]{(byte)0xc0, (byte)0xaf}, 2);
  rejects(new byte[]{(byte)0xed, (byte)0xa0, (byte)0x80}, 3);
  try { AttestationFile.read(null, 2); throw new AssertionError(); }
  catch (IOException expected) { count++; }
  rejects(new byte[AttestationFile.KEYBOX_LIMIT + 1], AttestationFile.KEYBOX_LIMIT);
  check(read("😀".getBytes(StandardCharsets.UTF_8), 4).equals("😀"));
  System.out.println("PASS " + count + " actual SAF-reader boundary checks");
 }
}''')
    run('javac', '--release', '17', '-d', str(tmp), str(sources[0]), str(test))
    run('java', '-cp', str(tmp), 'com.crdroid.settings.fragments.misc.AttestationFileTest')
print('PASS Java syntax (not semantic Android compile) for five UI sources')
