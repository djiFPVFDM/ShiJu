"""Build a development APK using Python 3, JDK 17 and Android SDK 35.
No downloads, Gradle or third-party Python packages are required.
"""
import argparse
import hashlib
import json
import os
import re
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

PROJECT = Path(__file__).resolve().parents[2]
ANDROID_NS = 'http://schemas.android.com/apk/res/android'

def main():
    if hasattr(sys.stdout, 'reconfigure'):
        sys.stdout.reconfigure(encoding='utf-8', errors='replace')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java-home', default=os.environ.get('JAVA_HOME'))
    parser.add_argument('--android-sdk', default=os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT'))
    parser.add_argument('--android-jar', type=Path, help='Optional explicit platform android.jar')
    parser.add_argument('--build-tools', type=Path, help='Optional explicit SDK Build-Tools directory')
    parser.add_argument('--work-dir', type=Path, default=PROJECT / 'build/manual-build')
    parser.add_argument('--output', type=Path)
    parser.add_argument('--keystore', type=Path, help='Existing development keystore, used to preserve update compatibility')
    parser.add_argument('--debuggable', action='store_true', help='Enable Android debugging for development')
    args = parser.parse_args()
    if not args.java_home or (not args.android_sdk and not (args.android_jar and args.build_tools)):
        parser.error('Set JAVA_HOME and ANDROID_HOME, or pass --java-home and --android-sdk.')
    java = Path(args.java_home).resolve() / 'bin'
    sdk = Path(args.android_sdk).resolve() if args.android_sdk else PROJECT
    android = args.android_jar.resolve() if args.android_jar else sdk / 'platforms/android-35/android.jar'
    bt = args.build_tools.resolve() if args.build_tools else sdk / 'build-tools/35.0.0'
    suffix = '.exe' if os.name == 'nt' else ''
    if not android.is_file() or not (bt / ('aapt2' + suffix)).is_file():
        parser.error('Install Android SDK Platform 35 and Build-Tools 35.0.0.')
    gradle = (PROJECT / 'app/build.gradle').read_text(encoding='utf-8')
    def setting(name, quoted=False):
        pattern = r'\b' + name + (r"\s+['\"]([^'\"]+)['\"]" if quoted else r'\s+(\d+)')
        match = re.search(pattern, gradle)
        if not match:
            parser.error('Missing Android configuration: ' + name)
        return match.group(1)
    version_name = setting('versionName', True)
    version_code = setting('versionCode')
    min_sdk = setting('minSdk')
    target_sdk = setting('targetSdk')
    output = (args.output or PROJECT / ('build/manual-build/ShiJu-' + version_name + '.apk')).resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    cache = args.work_dir.resolve()
    cache.mkdir(parents=True, exist_ok=True)
    # A fresh staging directory prevents stale classes entering the APK.
    out = Path(tempfile.mkdtemp(prefix='stage-', dir=cache))
    env = os.environ.copy()
    env['JAVA_HOME'] = str(java.parent)
    env['ANDROID_USER_HOME'] = str(cache / 'android-user')
    env['GRADLE_USER_HOME'] = str(cache / 'gradle-cache')
    def run(command):
        result = subprocess.run([str(a) for a in command], cwd=PROJECT, env=env,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        try:
            log = result.stdout.decode('utf-8')
        except UnicodeDecodeError:
            log = result.stdout.decode('mbcs' if os.name == 'nt' else 'utf-8', errors='replace')
        print(log, flush=True)
        if result.returncode:
            raise RuntimeError('Build failed: ' + str(command[0]))
        return log
    for name in ('gen', 'classes', 'dex'):
        (out / name).mkdir()
    ET.register_namespace('android', ANDROID_NS)
    tree = ET.parse(PROJECT / 'app/src/main/AndroidManifest.xml')
    manifest = tree.getroot()
    manifest.set('package', 'cn.dayline.app')
    manifest.find('application').set('{' + ANDROID_NS + '}debuggable', str(args.debuggable).lower())
    manifest_path = out / 'AndroidManifest.xml'
    tree.write(manifest_path, encoding='utf-8', xml_declaration=True)
    aapt = bt / ('aapt2' + suffix)
    run([aapt, 'compile', '--dir', PROJECT / 'app/src/main/res', '-o', out / 'resources.zip'])
    run([aapt, 'link', '-o', out / 'resources.apk', '-I', android,
         '--manifest', manifest_path, '--min-sdk-version', min_sdk, '--target-sdk-version', target_sdk,
         '--version-code', version_code, '--version-name', version_name, '--auto-add-overlay',
         '--java', out / 'gen', '-A', PROJECT / 'app/src/main/assets', out / 'resources.zip'])
    sources = sorted((PROJECT / 'app/src/main/java').rglob('*.java')) + sorted((out / 'gen').rglob('*.java'))
    argfile = out / 'javac.args'
    argfile.write_text('\n'.join('"' + str(p).replace('\\', '/') + '"' for p in sources), encoding='utf-8')
    boot = str(android) + os.pathsep + str(bt / 'core-lambda-stubs.jar')
    jvm = java / ('java' + suffix)
    run([jvm, '-Duser.language=en', '-Duser.country=US',
         Path(__file__).with_name('CompileSources.java'), boot, out / 'classes', argfile])
    classes = out / 'classes.jar'
    with zipfile.ZipFile(classes, 'w', zipfile.ZIP_DEFLATED) as z:
        for path in sorted((out / 'classes').rglob('*.class')):
            z.write(path, path.relative_to(out / 'classes').as_posix())
    run([jvm, '-cp', bt / 'lib/d8.jar', 'com.android.tools.r8.D8', '--release',
         '--min-api', min_sdk, '--lib', android, '--output', out / 'dex', classes])
    unsigned = out / 'unsigned.apk'
    with zipfile.ZipFile(out / 'resources.apk') as src, zipfile.ZipFile(unsigned, 'w') as dst:
        for info in src.infolist():
            dst.writestr(info, src.read(info.filename))
        for dex in sorted((out / 'dex').glob('*.dex')):
            dst.write(dex, dex.name, compress_type=zipfile.ZIP_DEFLATED)
    aligned = out / 'aligned.apk'
    run([bt / ('zipalign' + suffix), '-p', '-f', '4', unsigned, aligned])
    key = args.keystore.resolve() if args.keystore else cache / 'development.p12'
    if args.keystore and not key.is_file():
        parser.error('The requested existing keystore does not exist.')
    if not key.exists():
        run([java / ('keytool' + suffix), '-genkeypair', '-keystore', key,
             '-storetype', 'PKCS12', '-alias', 'shiju', '-keyalg', 'RSA', '-keysize', '2048',
             '-validity', '10000', '-storepass', 'android', '-keypass', 'android',
             '-dname', 'CN=ShiJu Development,O=ShiJu,C=CN'])
    signer = [jvm, '-jar', bt / 'lib/apksigner.jar']
    run(signer + ['sign', '--ks', key, '--ks-key-alias', 'shiju', '--ks-pass', 'pass:android',
                  '--key-pass', 'pass:android', '--v1-signing-enabled', 'true',
                  '--v2-signing-enabled', 'true', '--v3-signing-enabled', 'true',
                  '--v4-signing-enabled', 'false', '--min-sdk-version', min_sdk, '--out', output, aligned])
    verification = run(signer + ['verify', '--verbose', '--print-certs', output])
    badging = run([aapt, 'dump', 'badging', output])
    run([bt / ('zipalign' + suffix), '-c', '4', output])
    report = {'apk': output.name, 'sizeBytes': output.stat().st_size,
              'sha256': hashlib.sha256(output.read_bytes()).hexdigest(), 'minSdk': int(min_sdk),
              'targetSdk': int(target_sdk), 'versionCode': int(version_code), 'versionName': version_name,
              'debuggable': args.debuggable, 'signatureVerification': verification,
              'manifestBadging': badging, 'runtimeDeviceTested': False}
    output.with_suffix('.build-report.json').write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding='utf-8')
    print('APK:', output)
    print('SHA-256:', report['sha256'])

if __name__ == '__main__':
    main()
