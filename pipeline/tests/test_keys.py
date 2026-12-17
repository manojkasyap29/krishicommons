"""Tests for the common key.

These need the reference data loaded (``cli load-reference``), because resolution is
a database lookup by design — the synonym and district tables are curated data under
review, not constants in code, and testing against a mock would test the mock.
"""

from __future__ import annotations

from datetime import date

import pytest

from krishi_pipeline import keys


@pytest.fixture(scope="module", autouse=True)
def reference_loaded():
    from krishi_pipeline import db
    if not db.scalar("SELECT count(*) FROM ref_crop_synonym"):
        pytest.skip("Reference data not loaded: run `cli load-reference`")
    keys.clear_caches()


class TestCropResolution:
    @pytest.mark.parametrize("raw, expected", [
        ("Ragi", "finger_millet"),            # Kannada, the seeded content's crop
        ("ragi", "finger_millet"),            # case
        ("Finger millet", "finger_millet"),   # canonical
        ("avare", "field_bean"),              # the glossary's own example
        ("Avarai", "field_bean"),             # Tamil
        ("Paddy", "rice"),                    # trade name
        ("Thakkali", "tomato"),               # Tamil / Malayalam
        ("Kurumulaku", "black_pepper"),       # Malayalam
        ("Chemmeen", "shrimp"),               # Malayalam, fishery
        ("Bhains", "buffalo"),                # Hindi, livestock
    ])
    def test_known_names_resolve(self, raw, expected):
        assert keys.resolve_crop(raw) == expected

    def test_parenthetical_is_stripped(self):
        """Government exports write "Paddy (Dhan)" and "Brinjal - Long"."""
        assert keys.resolve_crop("Paddy (Dhan)") == "rice"
        assert keys.resolve_crop("Brinjal - Long") == "brinjal"

    def test_misspelling_resolves_by_similarity(self):
        assert keys.resolve_crop("Tomoto") == "tomato"

    def test_unknown_stays_unknown(self):
        """Conservative by design: a wrong crop is worse than no crop, because the
        filter would then exclude everything that actually applies."""
        assert keys.resolve_crop("nonsense crop xyz") is None
        assert keys.resolve_crop("") is None
        assert keys.resolve_crop(None) is None


class TestZoneResolution:
    @pytest.mark.parametrize("state, district, expected", [
        ("Karnataka", "Kolar", "ACZ10"),
        ("Kerala", "Alappuzha", "ACZ12"),
        ("Rajasthan", "Barmer", "ACZ14"),
        ("Punjab", "Ludhiana", "ACZ06"),
    ])
    def test_districts_map_to_zones(self, state, district, expected):
        assert keys.resolve_zone(state, district) == expected

    @pytest.mark.parametrize("state, district, expected", [
        ("Karnataka", "Bangalore", "ACZ10"),   # pre-rename
        ("Kerala", "Alleppey", "ACZ12"),
        ("Maharashtra", "Poona", "ACZ09"),
        ("Andhra Pradesh", "Cuddapah", "ACZ10"),
    ])
    def test_historic_names_still_resolve(self, state, district, expected):
        """Government datasets still use the old district names."""
        assert keys.resolve_zone(state, district) == expected

    def test_whitespace_is_tolerated(self):
        assert keys.resolve_zone("Karnataka", "  Kolar  ") == "ACZ10"

    def test_unmapped_district_is_none(self):
        assert keys.resolve_zone("Karnataka", "Nowhere District") is None
        assert keys.resolve_zone("Karnataka", None) is None


class TestSeason:
    @pytest.mark.parametrize("when, expected", [
        (date(2025, 7, 15), "kharif"),
        (date(2025, 12, 1), "rabi"),
        (date(2025, 1, 10), "rabi"),    # rabi wraps the year end
        (date(2025, 4, 20), "zaid"),
    ])
    def test_date_to_season(self, when, expected):
        assert keys.resolve_season(when) == expected

    def test_none_date(self):
        assert keys.resolve_season(None) is None

    @pytest.mark.parametrize("raw, expected", [
        ("summer", "zaid"),        # what the seeded content actually uses
        ("monsoon", "kharif"),
        ("Kharif", "kharif"),
        ("year_round", "year_round"),
        ("nonsense", None),
    ])
    def test_variants_normalise(self, raw, expected):
        assert keys.normalise_season(raw) == expected


class TestStage:
    def test_stage_from_sowing_date(self):
        stage = keys.resolve_stage("finger_millet", date(2025, 6, 1),
                                   on=date(2025, 7, 1))
        assert stage == "vegetative"

    def test_sowing_in_the_future_is_no_stage(self):
        assert keys.resolve_stage("rice", date(2025, 8, 1), on=date(2025, 7, 1)) is None

    def test_no_sowing_date_means_no_stage(self):
        """Stage is the one axis that genuinely cannot be guessed from location."""
        assert keys.resolve_stage("rice", None) is None


class TestContextKey:
    def test_specificity_counts_pinned_axes(self):
        assert keys.ContextKey().specificity == 0
        assert keys.ContextKey(crop_id="rice", zone_id="ACZ12").specificity == 2

    def test_full_resolution(self):
        key = keys.resolve(crop_text="Ragi", state="Karnataka", district="Kolar",
                           when=date(2025, 7, 15), sown_on=date(2025, 6, 20))
        assert key.crop_id == "finger_millet"
        assert key.zone_id == "ACZ10"
        assert key.season == "kharif"
        assert key.stage_id is not None


class TestNormalise:
    def test_unicode_forms_compare_equal(self):
        """The same Kannada word typed two ways must normalise to one string."""
        assert keys.normalise("Ragi") == keys.normalise("  RAGI  ")
        assert keys.normalise("field-bean") == keys.normalise("field bean")

    def test_empty(self):
        assert keys.normalise("") == ""
