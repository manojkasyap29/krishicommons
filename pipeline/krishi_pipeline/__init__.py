"""Krishi Commons data pipeline.

Three layers, three failure modes:

    staging   raw payloads, never edited          — a parser bug costs nothing
    clean     parsed, typed, keyed                — one row per real-world fact
    serving   documents + chunks + embeddings     — what retrieval reads

Everything in the clean and serving layers is resolved onto the same four-part key
(crop, zone, season, crop stage). See ``keys.py``: that key is the reason this
project can refuse to hand Kerala advice to a farmer in Rajasthan.
"""

__version__ = "0.1.0"
