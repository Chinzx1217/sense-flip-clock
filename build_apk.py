"""The APK without Gradle: aapt2 (resources + manifest), javac, d8, zipalign, apksigner.
    python build_apk.py             ->  build/SenseFlipClock.apk
    python build_apk.py --deliver   ->  also copied to E:\\Download\\SenseFlipClock.apk
    python build_apk.py --watcher   ->  build/SenseFlipClock-HomeReturn.apk (with the accessibility service)"""
import glob
import os
import shutil
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
SDK = os.environ.get("ANDROID_HOME", r"E:\Android Studio SDK")
BT = os.path.join(SDK, "build-tools", "35.0.0")
JAR = os.path.join(SDK, "platforms", "android-35", "android.jar")
OUT = os.path.join(HERE, "build")
DELIVER = os.environ.get("CLOCK_DELIVER", r"E:\Download\SenseFlipClock.apk")
# The normal APK has no accessibility service in its manifest: some phones' Play Protect refuses to install
# a sideloaded APK that declares one. --watcher builds SenseFlipClock-HomeReturn.apk, the same app with the
# service (the switch "play once when back on the home screen").
PLAIN = "--watcher" not in sys.argv
if not PLAIN:
    DELIVER = DELIVER[:-4] + "-HomeReturn.apk"


def run(cmd):
    r = subprocess.run(cmd, cwd=HERE, creationflags=0x40, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode != 0:
        print(" ".join(cmd))
        print(r.stdout[-6000:])
        print(r.stderr[-6000:])
        sys.exit(1)
    return r


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    os.makedirs(OUT)
    gen, classes, dex = (os.path.join(OUT, d) for d in ("gen", "classes", "dex"))
    for d in (gen, classes, dex):
        os.makedirs(d)
    flat = os.path.join(OUT, "res.zip")
    run([os.path.join(BT, "aapt2.exe"), "compile", "--dir", os.path.join(HERE, "res"), "-o", flat])
    base = os.path.join(OUT, "base.apk")
    manifest = os.path.join(HERE, "AndroidManifest.xml")
    if PLAIN:
        import re
        text = open(manifest, encoding="utf-8").read()
        text, n = re.subn(r'<service android:name="\.Watcher".*?</service>', "", text, flags=re.S)
        assert n == 1
        manifest = os.path.join(OUT, "AndroidManifest.xml")
        open(manifest, "w", encoding="utf-8").write(text)
    run([os.path.join(BT, "aapt2.exe"), "link", "-I", JAR, "--manifest", manifest,
         "--min-sdk-version", "8", "--target-sdk-version", "35", "--java", gen, "-A", os.path.join(HERE, "assets"), "-o", base, flat])
    sources = glob.glob(os.path.join(HERE, "src", "**", "*.java"), recursive=True) + \
        glob.glob(os.path.join(gen, "**", "*.java"), recursive=True)
    run(["javac", "--release", "11", "-encoding", "UTF-8", "-nowarn", "-cp", JAR, "-d", classes] + sources)
    class_files = glob.glob(os.path.join(classes, "**", "*.class"), recursive=True)
    run([os.path.join(BT, "d8.bat"), "--release", "--min-api", "8", "--lib", JAR, "--output", dex] + class_files)
    unsigned = os.path.join(OUT, "unsigned.apk")
    shutil.copy(base, unsigned)
    with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_DEFLATED) as z:
        z.write(os.path.join(dex, "classes.dex"), "classes.dex")
    aligned = os.path.join(OUT, "aligned.apk")
    run([os.path.join(BT, "zipalign.exe"), "-f", "-p", "4", unsigned, aligned])
    key = os.path.join(HERE, "clock.keystore")
    if not os.path.exists(key):
        run(["keytool", "-genkeypair", "-keystore", key, "-storepass", "clock123", "-keypass", "clock123", "-alias", "clock",
             "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=SenseFlipClock"])
    final = os.path.join(OUT, "SenseFlipClock.apk" if PLAIN else "SenseFlipClock-HomeReturn.apk")
    run([os.path.join(BT, "apksigner.bat"), "sign", "--ks", key, "--ks-pass", "pass:clock123", "--ks-key-alias", "clock",
         "--out", final, aligned])
    if "--deliver" in sys.argv:
        shutil.copy(final, DELIVER)
    print("built", final, os.path.getsize(final), "bytes", "->" if "--deliver" in sys.argv else "", DELIVER if "--deliver" in sys.argv else "")


if __name__ == "__main__":
    main()
