#!/usr/bin/env python3
import argparse
import os
import re
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

EXTRACTOR = "androidx.media3.extractor.mkv.MatroskaExtractor"
DECODER = "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DrainingDecoder"
CONTRACTS = {
    "media3-extractor": {
        EXTRACTOR: {
            " reader;": "Landroidx/media3/extractor/mkv/EbmlReader;",
            " tracks;": "Landroid/util/SparseArray;",
            " currentTrack;": "Landroidx/media3/extractor/mkv/MatroskaExtractor$Track;",
        },
        f"{EXTRACTOR}$Track": {
            " codecPrivate;": "[B",
            " format;": "Landroidx/media3/common/Format;",
            " output;": "Landroidx/media3/extractor/TrackOutput;",
            " waitingForDtsAnalysis;": "Z",
        },
        "androidx.media3.extractor.mkv.DefaultEbmlReader": {" processor;": "Landroidx/media3/extractor/mkv/EbmlProcessor;"},
    },
    "nextlib-media3ext": {
        DECODER: {
            f" {DECODER}(": "([Landroidx/media3/decoder/DecoderInputBuffer;[Landroidx/media3/decoder/DecoderOutputBuffer;)V",
            " decode(": "(Landroidx/media3/decoder/DecoderInputBuffer;Landroidx/media3/decoder/DecoderOutputBuffer;Z)Z",
            " releaseOutputBuffer(": "(Landroidx/media3/decoder/DecoderOutputBuffer;)V",
        },
    },
}


def check_archive(javap: Path, archive: Path, contracts: dict[str, dict[str, str]]) -> None:
    with TemporaryDirectory() as temp_dir, ZipFile(archive) as aar:
        classes_jar = Path(temp_dir) / "classes.jar"
        classes_jar.write_bytes(aar.read("classes.jar"))
        for class_name, members in contracts.items():
            result = subprocess.run(
                [
                    str(javap), "-J-Duser.language=en", "-J-Dfile.encoding=UTF-8",
                    "-p", "-s", "-classpath", str(classes_jar), class_name,
                ],
                capture_output=True,
                text=True,
                encoding="utf-8",
                errors="replace",
                check=False,
            )
            if result.returncode != 0:
                raise SystemExit(f"error: {archive.name} lacks {class_name}: {result.stderr.strip()}")
            declarations = re.findall(r"^  (.+)\n\s+descriptor: (\S+)$", result.stdout, re.MULTILINE)
            for member, descriptor in members.items():
                if not any(member in declaration and signature == descriptor for declaration, signature in declarations):
                    raise SystemExit(f"error: {archive.name} is incompatible: {class_name}{member} needs {descriptor}")
    print(f"[ ok ] {archive.name}: {sum(map(len, contracts.values()))} Windows Media members")


def main() -> None:
    parser = argparse.ArgumentParser(description="Check the resolved Media3 and Nextlib AARs used by Windows Media playback.")
    parser.add_argument("java_home", type=Path)
    parser.add_argument("archives", nargs=2, type=Path)
    args = parser.parse_args()
    javap = args.java_home / "bin" / ("javap.exe" if os.name == "nt" else "javap")
    for module, contracts in CONTRACTS.items():
        archives = [archive for archive in args.archives if archive.name.startswith(f"{module}-") and archive.suffix == ".aar"]
        if len(archives) != 1:
            raise SystemExit(f"error: expected one resolved {module} AAR")
        check_archive(javap, archives[0], contracts)


if __name__ == "__main__":
    main()
