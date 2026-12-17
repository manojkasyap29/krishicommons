"""Data sources. Each module extracts into staging and transforms into clean."""

from . import advisory, agmarknet, kcc, weather  # noqa: F401

REGISTRY = {
    "kcc": kcc,
    "agmarknet": agmarknet,
    "weather": weather,
    "advisory": advisory,
}
