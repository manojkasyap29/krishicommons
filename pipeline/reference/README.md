# Reference data

The tables the common key resolves against. Small, curated, and version-controlled on
purpose: these are the files that decide whether a farmer's question reaches the right
knowledge, so they belong in review, not in a notebook.

| File | Loads into | Notes |
|---|---|---|
| `zones.csv` | `ref_zone` | The Planning Commission's 15 agro-climatic zones. Complete. |
| `districts.csv` | `ref_district_zone` | District → zone. **A starter set (~145 districts)** covering the states in the seed data and the main agricultural states. India has ~780 districts; extend this as you ingest data from new states. An unmapped district is reported by the `kcc_zone_resolution_rate` quality check rather than silently dropped. |
| `seasons.csv` | `ref_season` | Kharif / rabi / zaid month windows. Rabi wraps the year end, which `keys.resolve_season` handles. |
| `stages.csv` | `ref_crop_stage` | Seven ordered crop stages. |
| `crops.csv` | `ref_crop` | 33 crops, livestock and fishery species — the ones the seeded content and the main datasets actually mention. |
| `crop_synonyms.csv` | `ref_crop_synonym` | 94 local, trade and misspelled names across Kannada, Malayalam, Marathi, Hindi, Tamil and Telugu. **This is the file that makes a question about *avare* reach a card about field bean.** Grow it whenever the crop resolution check dips. |
| `crop_calendar.csv` | `ref_crop_calendar` | Days-from-sowing windows per stage, for 11 crops. **Indicative defaults**, with `zone_id` and `season` left blank so they apply everywhere until a zone-specific row is added — a longer-duration rice variety in the Cauvery delta genuinely differs from an upland one, and the resolver prefers the more specific row when it exists. |

Reload after editing:

```
python -m krishi_pipeline.cli load-reference
```

It is an upsert, so reloading is safe and only changed rows are written.
