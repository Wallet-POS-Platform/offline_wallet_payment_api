import json
from pathlib import Path
from typing import Any


class ProfileStore:
    def save(self, directory: Path, profile: dict[str, Any]) -> None:
        directory.mkdir(parents=True, exist_ok=True)
        (directory / "profile.json").write_text(
            json.dumps(profile, indent=2),
            encoding="utf-8",
        )
