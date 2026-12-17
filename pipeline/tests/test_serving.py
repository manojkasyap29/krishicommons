"""Tests for chunking, which decides what retrieval can ever find."""

from __future__ import annotations

from krishi_pipeline import serving


class TestChunking:
    def test_short_text_is_one_chunk(self):
        assert list(serving.chunk_text("Apply 25 kg urea per acre.")) == [
            "Apply 25 kg urea per acre."
        ]

    def test_empty_text_yields_nothing(self):
        assert list(serving.chunk_text("")) == []
        assert list(serving.chunk_text("   ")) == []

    def test_long_text_splits(self):
        paragraphs = "\n\n".join(f"Paragraph {i}. " + ("word " * 60) for i in range(8))
        chunks = list(serving.chunk_text(paragraphs, size=500, overlap=80))
        assert len(chunks) > 1
        assert all(chunk.strip() for chunk in chunks)

    def test_oversized_paragraph_is_hard_split(self):
        """A single paragraph longer than the window must still be chunked, not
        dropped — advisory PDFs produce exactly this."""
        chunks = list(serving.chunk_text("x" * 3000, size=500, overlap=50))
        assert len(chunks) > 1
        assert sum(len(c) for c in chunks) >= 3000 - 100

    def test_nothing_is_lost(self):
        text = "\n\n".join(f"Instruction {i} with a dose of {i * 2} ml per litre."
                           for i in range(20))
        chunks = list(serving.chunk_text(text, size=300, overlap=50))
        joined = " ".join(chunks)
        for i in range(20):
            assert f"Instruction {i} " in joined
