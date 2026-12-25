"""Local-only normalization; never extracts arbitrary ZIP members or sends data."""
import csv
import io
import json
import shutil
import sys
import zipfile
from pathlib import Path


def prepare(source, destination):
    source, destination = Path(source), Path(destination)
    destination.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(source, destination / "original.zip")
    with zipfile.ZipFile(source) as archive:
        def rows(name):
            if name not in archive.namelist():
                return []
            info = archive.getinfo(name)
            if info.file_size > 10_000_000:
                raise ValueError("CSV exceeds local import limit")
            return list(csv.DictReader(io.StringIO(archive.read(name).decode("utf-8-sig"))))
        watched, ratings = rows("watched.csv"), rows("ratings.csv")
        watchlist, reviews, likes = rows("watchlist.csv"), rows("reviews.csv"), rows("likes/films.csv")
        identity = lambda row: row.get("Letterboxd URI") or (row.get("Name"), row.get("Year"))
        rated = {identity(row): row for row in ratings}
        reviewed = {identity(row): row for row in reviews}
        liked = {identity(row) for row in likes}
        movies = {}
        for row in watched + ratings:
            key = identity(row)
            merged = dict(row)
            merged.update(rated.get(key, {}))
            merged.update(reviewed.get(key, {}))
            merged["Liked"] = "true" if key in liked else "false"
            movies[key] = merged
        columns = ["Name", "Year", "Letterboxd URI", "Rating", "Watched Date", "Review", "Tags", "Liked"]
        for name, data in [("watched-normalized.csv", list(movies.values())), ("watchlist-normalized.csv", watchlist)]:
            with (destination / name).open("w", encoding="utf-8", newline="") as stream:
                writer = csv.DictWriter(stream, fieldnames=columns, extrasaction="ignore")
                writer.writeheader()
                writer.writerows(data)
        summary = dict(watched=len(watched), ratings=len(ratings), unique_watched=len(movies), watchlist=len(watchlist), reviews=len(reviews), favorites=len(likes))
        (destination / "summary.json").write_text(json.dumps(summary), encoding="utf-8")
        return summary


if __name__ == "__main__":
    print(json.dumps(prepare(sys.argv[1], sys.argv[2])))
