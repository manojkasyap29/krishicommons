"""Configuration, read once from the environment.

Nothing here has a secret as its default. A missing DSN is a loud failure at import
time rather than a confusing connection error five minutes into a load.
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path

from dotenv import load_dotenv

# Repository root: pipeline/krishi_pipeline/config.py -> pipeline -> repo
REPO_ROOT = Path(__file__).resolve().parents[2]
PIPELINE_ROOT = REPO_ROOT / "pipeline"
REFERENCE_DIR = PIPELINE_ROOT / "reference"
DATA_DIR = REPO_ROOT / "data"
RAW_DIR = DATA_DIR / "raw"

load_dotenv(REPO_ROOT / ".env")


def _require(name: str) -> str:
    value = os.getenv(name)
    if not value:
        raise RuntimeError(
            f"{name} is not set. Copy .env.example to .env and fill it in."
        )
    return value


@dataclass(frozen=True)
class Settings:
    dsn: str
    data_gov_api_key: str | None
    embedding_model: str
    # Chunking. 900 characters with a 150 overlap keeps a single agronomic
    # instruction ("spray X at Y ml per litre, 20 days after sowing") inside one
    # chunk most of the time, which matters more here than packing tokens.
    chunk_chars: int = 900
    chunk_overlap: int = 150
    embedding_dim: int = 384

    @classmethod
    def load(cls) -> "Settings":
        return cls(
            dsn=_require("PIPELINE_DB_DSN"),
            data_gov_api_key=os.getenv("DATA_GOV_IN_API_KEY") or None,
            embedding_model=os.getenv(
                "EMBEDDING_MODEL", "intfloat/multilingual-e5-small"
            ),
        )


def settings() -> Settings:
    return Settings.load()
