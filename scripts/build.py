#!/usr/bin/env python3
"""Build against a local WebStorm SDK, using its bundled JDK. No downloads."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
parser = argparse.ArgumentParser()
parser.add_argument("--ide", default=os.environ.get("WEBSTORM_HOME", str(Path.home() / "Applications/WebStorm.app/Contents")))
args = parser.parse_args()
sdk = Path(args.ide).expanduser().resolve()
if sdk.suffix == ".app":
    sdk /= "Contents"
jdk = sdk / "jbr/Contents/Home"
if not jdk.is_dir():
    jdk = sdk / "jbr"
javac = jdk / "bin/javac"
if not javac.is_file() or not (sdk / "lib").is_dir():
    parser.error("WebStorm SDK/JDK not found; pass --ide /path/to/WebStorm.app")

build = ROOT / "build"
classes = build / "classes"
if classes.exists():
    shutil.rmtree(classes)
classes.mkdir(parents=True)
classpath = os.pathsep.join(str(p) for p in (sdk / "lib").rglob("*.jar"))
sources = sorted((ROOT / "src/main/java").rglob("*.java"))
subprocess.run([str(javac), "--release", "25", "-encoding", "UTF-8", "-proc:none", "-classpath", classpath,
                "-d", str(classes), *map(str, sources)], check=True)

tests = sorted((ROOT / "src/test/java").rglob("*.java"))
if tests:
    test_classes = build / "test-classes"
    test_classes.mkdir(exist_ok=True)
    subprocess.run([str(javac), "--release", "25", "-encoding", "UTF-8", "-classpath", str(classes),
                    "-d", str(test_classes), *map(str, tests)], check=True)
    subprocess.run([str(jdk / "bin/java"), "-ea", "-classpath", os.pathsep.join(map(str, [classes, test_classes])),
                    "dev.aicomments.PromptFormatterTest"], check=True)

artifact = build / "ai-comments.jar"
with zipfile.ZipFile(artifact, "w", zipfile.ZIP_DEFLATED) as jar:
    for directory in [classes, ROOT / "src/main/resources"]:
        for path in sorted(directory.rglob("*")):
            if path.is_file():
                jar.write(path, path.relative_to(directory))
version = ET.parse(ROOT / "src/main/resources/META-INF/plugin.xml").getroot().findtext("version")
dist = build / f"distributions/ai-comments-{version}.zip"
dist.parent.mkdir(exist_ok=True)
with zipfile.ZipFile(dist, "w", zipfile.ZIP_DEFLATED) as archive:
    archive.write(artifact, "ai-comments/lib/ai-comments.jar")
print(f"Built {dist}")
