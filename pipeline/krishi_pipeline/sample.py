"""A small synthetic KCC-shaped sample.

The real Kisan Call Centre export is a manual download and needs an API key, so the
pipeline would otherwise be unrunnable on a fresh clone — and an unrunnable pipeline
cannot be demonstrated or tested. These rows have the same column names and the same
messiness as the real export (old district names, local crop names, mixed date
formats, a blank answer, a row with no question) so the transform, the key resolver
and the quality checks all get exercised for real.

This is sample data and is labelled as such. It is not a substitute for the real
corpus and must not be presented as results.
"""

from __future__ import annotations

from collections.abc import Iterator
from typing import Any

from .runner import Batch

SOURCE_KEY = "kcc"

ROWS: list[dict[str, Any]] = [
    {"StateName": "Karnataka", "DistrictName": "Kolar", "Crop": "Ragi",
     "CreatedOn": "15-07-2025", "Category": "Plant Protection",
     "QueryText": "Ragi crop is showing yellowing of lower leaves 30 days after sowing. What should be applied?",
     "KccAns": "Yellowing of lower leaves at this stage usually indicates nitrogen deficiency. Apply 25 kg urea per acre as top dressing and irrigate lightly. Confirm with the local KVK before applying if the field was waterlogged."},
    {"StateName": "Karnataka", "DistrictName": "Bangalore", "Crop": "Avare",
     "CreatedOn": "02-08-2025", "Category": "Agronomy",
     "QueryText": "What is the correct spacing for avare intercropped with ragi?",
     "KccAns": "In the ragi based cropping system, sow field bean as every eighth row of ragi, maintaining 30 cm between plants within the row. This gives the bean enough light without reducing the ragi stand."},
    {"StateName": "Kerala", "DistrictName": "Alleppey", "Crop": "Paddy (Dhan)",
     "CreatedOn": "2025-11-05", "Category": "Plant Protection",
     "QueryText": "Brown plant hopper seen at the base of pokkali paddy. Which pesticide is safe before harvest?",
     "KccAns": "Brown plant hopper near harvest should not be treated with a systemic insecticide because of the pre-harvest interval. Drain the field for three days and consult the Krishi Bhavan, since pokkali fields alternate with shrimp and residues affect the next cycle."},
    {"StateName": "Maharashtra", "DistrictName": "Nashik", "Crop": "Onion",
     "CreatedOn": "12-01-2025", "Category": "Storage",
     "QueryText": "Onion bulbs are rotting in storage within one month. What is the reason?",
     "KccAns": "Storage rot in onion is usually from harvesting before the neck fell over, or from storing bulbs with high moisture. Cure the bulbs in shade for 10 to 12 days before storing and keep the store ventilated."},
    {"StateName": "Telangana", "DistrictName": "Rangareddy", "Crop": "Cotton",
     "CreatedOn": "20-09-2025", "Category": "Plant Protection",
     "QueryText": "Pink bollworm found in cotton bolls. What control measure is recommended?",
     "KccAns": "Install pheromone traps at eight per acre and remove and destroy affected bolls. If the infestation crosses the economic threshold, consult the KVK for a recommended insecticide and rotate the mode of action."},
    {"StateName": "Tamil Nadu", "DistrictName": "Coimbatore", "Crop": "Thakkali",
     "CreatedOn": "10-01-2025", "Category": "Plant Protection",
     "QueryText": "Tomato leaves are curling upward and plants are stunted. What is this?",
     "KccAns": "Upward leaf curl with stunting in tomato is typically tomato leaf curl virus, spread by whitefly. Remove affected plants, control whitefly with yellow sticky traps, and use resistant varieties in the next planting. The virus itself cannot be cured."},
    {"StateName": "Kerala", "DistrictName": "Idukki", "Crop": "Kurumulaku",
     "CreatedOn": "2025-12-01", "Category": "Plant Protection",
     "QueryText": "Black pepper vines are wilting after the heavy rain. What should be done?",
     "KccAns": "Sudden wilt in pepper after heavy rain is usually Phytophthora foot rot. Improve drainage immediately, remove severely affected vines, and apply a recommended fungicide drench around the collar region. Prevention needs drainage work before the monsoon, not treatment after."},
    {"StateName": "Uttar Pradesh", "DistrictName": "Meerut", "Crop": "Bhains",
     "CreatedOn": "01-03-2025", "Category": "Animal Husbandry",
     "QueryText": "Buffalo is not coming into heat after calving. What can be done?",
     "KccAns": "Anoestrus after calving is commonly due to poor body condition or mineral deficiency. Provide a mineral mixture of 30 g per day and ensure adequate green fodder. A veterinary examination is needed to rule out other causes."},
    # Deliberately imperfect rows, so the quality checks have something to find.
    {"StateName": "Karnataka", "DistrictName": "Kolar", "Crop": "Tomoto",
     "CreatedOn": "05-07-2025", "Category": "Agronomy",
     "QueryText": "When to stake tomato plants?", "KccAns": ""},
    {"StateName": "Karnataka", "DistrictName": "Nowhere District", "Crop": "Ragi",
     "CreatedOn": "18-07-2025", "Category": "Agronomy",
     "QueryText": "How much seed is needed per acre for ragi line sowing?",
     "KccAns": "Line sowing of finger millet needs about 4 kg of seed per acre, compared with 10 kg for broadcasting. Treat the seed before sowing."},
    {"StateName": "Karnataka", "DistrictName": "Kolar", "Crop": "",
     "CreatedOn": "", "Category": "", "QueryText": "", "KccAns": ""},
]


def extract(batch: Batch, **_: Any) -> Iterator[tuple[str, dict[str, Any]]]:
    from .sources.kcc import _row_id

    for index, record in enumerate(ROWS):
        yield _row_id(record, index), record
    batch.watermark = "sample"
