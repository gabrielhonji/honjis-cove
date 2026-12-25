"""Create local synthetic media only; requires a development FFmpeg executable."""
import argparse
import json
from pathlib import Path
import subprocess

dev = Path(__file__).resolve().parents[2] / ".cove-dev"
parser = argparse.ArgumentParser()
parser.add_argument("--ffmpeg", type=Path, required=True)
args = parser.parse_args()
out = dev / "media"
out.mkdir(parents=True, exist_ok=True)
tags = ["pt-BR", "pt-PT", "por", "pob", "eng"]
for tag in tags:
    cues = []
    for number, second in enumerate(range(0, 120, 5), 1):
        minute, sec = divmod(second, 60)
        cues.append(f"{number}\n00:{minute:02}:{sec:02},000 --> 00:{minute:02}:{sec:02},900\n{tag} | synthetic cue T={second:03}s\n")
    (out / f"{tag}.srt").write_text("\n".join(cues), encoding="utf-8")
chapters = [
    (0, 5000, "Recap"), (5000, 10000, "Main"), (10000, 20000, "Intro"),
    (20000, 30000, "Main"), (30000, 40000, "Chapter 3"),
    (40000, 110000, "Main"), (110000, 120000, "Credits"),
]
(out / "chapters.txt").write_text(";FFMETADATA1\n" + "".join(
    f"[CHAPTER]\nTIMEBASE=1/1000\nSTART={start}\nEND={end}\ntitle={title}\n"
    for start, end, title in chapters
), encoding="utf-8")

def run(arguments):
    result = subprocess.run([str(args.ffmpeg), "-hide_banner", "-loglevel", "error", *arguments], capture_output=True, text=True)
    if result.returncode:
        raise RuntimeError(result.stderr)
    return result.stdout.strip()

a, b = out / "synthetic-a.mkv", out / "synthetic-b.mkv"
command = ["-y", "-f", "lavfi", "-i", "testsrc2=size=640x360:rate=24:duration=120"]
for frequency in [440, 880]:
    command += ["-f", "lavfi", "-i", f"sine=frequency={frequency}:sample_rate=48000:duration=120"]
for tag in tags:
    command += ["-i", str(out / f"{tag}.srt")]
command += ["-f", "ffmetadata", "-i", str(out / "chapters.txt"), "-map", "0:v", "-map", "1:a", "-map", "2:a"]
for index in range(3, 8):
    command += ["-map", f"{index}:s"]
command += ["-map_metadata", "8", "-map_chapters", "8", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "28", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "64k", "-c:s", "srt"]
for index, tag in enumerate(["pt-BR", "eng"]):
    command += [f"-metadata:s:a:{index}", f"language={tag}", f"-metadata:s:a:{index}", "title=Synthetic tone"]
for index, tag in enumerate(tags):
    command += [f"-metadata:s:s:{index}", f"language={tag}", f"-metadata:s:s:{index}", "title=Full"]
run(command + [str(a)])
# Same encoded video and audio, different track order to exercise ID-independent choices.
command = ["-y", "-i", str(a), "-map", "0:v", "-map", "0:a:1", "-map", "0:a:0"]
for index in [4, 3, 2, 1, 0]:
    command += ["-map", f"0:s:{index}"]
run(command + ["-map_chapters", "0", "-c", "copy", str(b)])
hashes = [run(["-i", str(media), "-map", "0:v:0", "-c", "copy", "-f", "hash", "-hash", "sha256", "-"]) for media in [a, b]]
assert hashes[0] == hashes[1], "Sources must contain the same video edition"
summary = {"duration_seconds": 120, "subtitle_tags": tags, "video_stream_hash": hashes[0], "files": [{"name": p.name, "bytes": p.stat().st_size} for p in [a, b]]}
(out / "fixture.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
print(json.dumps(summary))
