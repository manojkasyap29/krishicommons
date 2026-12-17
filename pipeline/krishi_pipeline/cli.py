"""Pipeline entry point.

    python -m krishi_pipeline.cli <command> [options]

Every command is a thin wrapper over a function that can equally be called from the
Airflow DAG in ``dags/``, or from a test. The CLI exists so the pipeline can be run
and demonstrated without an orchestrator installed — an orchestrator you cannot run
locally is an orchestrator you cannot debug.
"""

from __future__ import annotations

import argparse
import json
import logging
import sys

from . import db, evaluate, quality, reference, runner, serving


def _setup_logging(verbose: bool) -> None:
    logging.basicConfig(
        level=logging.DEBUG if verbose else logging.INFO,
        format="%(asctime)s %(levelname)-7s %(name)s: %(message)s",
        datefmt="%H:%M:%S",
    )


# --------------------------------------------------------------- commands

def cmd_load_reference(args: argparse.Namespace) -> int:
    counts = reference.load_all()
    print(json.dumps(counts, indent=2))
    return 0


def cmd_ingest_kcc(args: argparse.Namespace) -> int:
    from .sources import kcc

    with runner.batch("kcc") as batch:
        if args.sample:
            from . import sample
            rows = sample.extract(batch)
        elif args.file:
            rows = kcc.extract_file(batch, args.file, max_rows=args.max_rows)
        else:
            rows = kcc.extract_api(batch, resource_id=args.resource_id,
                                   max_rows=args.max_rows)
        runner.stage_rows(batch, rows)
        kcc.transform(batch)
        quality.run_checks(quality.KCC_CHECKS, batch.batch_id)
    return 0


def cmd_ingest_prices(args: argparse.Namespace) -> int:
    from .sources import agmarknet

    with runner.batch("agmarknet") as batch:
        rows = (agmarknet.extract_file(batch, args.file, max_rows=args.max_rows)
                if args.file else
                agmarknet.extract_api(batch, resource_id=args.resource_id,
                                      max_rows=args.max_rows))
        runner.stage_rows(batch, rows)
        agmarknet.transform(batch)
        quality.run_checks(quality.PRICE_CHECKS, batch.batch_id)
    return 0


def cmd_ingest_weather(args: argparse.Namespace) -> int:
    from .sources import weather

    with runner.batch("weather") as batch:
        runner.stage_rows(batch, weather.extract_api(batch, days=args.days))
        weather.transform(batch)
    return 0


def cmd_ingest_advisories(args: argparse.Namespace) -> int:
    from .sources import advisory

    with runner.batch("advisory") as batch:
        runner.stage_rows(batch, advisory.extract_files(batch, args.folder))
        advisory.transform(batch)
    return 0


def cmd_build_serving(args: argparse.Namespace) -> int:
    with runner.batch("serving") as batch:
        counts = serving.rebuild_all(batch, kcc_limit=args.kcc_limit)
        quality.run_checks(
            [c for c in quality.SERVING_CHECKS if c.name != "chunks_embedded"],
            batch.batch_id,
        )
    print(json.dumps(counts, indent=2))
    return 0


def cmd_embed(args: argparse.Namespace) -> int:
    from . import embed

    with runner.batch("embed") as batch:
        count = embed.embed_pending(batch, limit=args.limit, batch_size=args.batch_size)
        if count and not args.skip_reindex:
            embed.reindex()
        quality.run_checks(quality.SERVING_CHECKS, batch.batch_id)
    print(f"embedded {count} chunks")
    return 0


def cmd_build_eval_set(args: argparse.Namespace) -> int:
    if args.reset:
        evaluate.clear_eval_questions()
    count = evaluate.build_from_kcc(limit=args.limit)
    print(f"built {count} evaluation questions")
    return 0


def cmd_evaluate(args: argparse.Namespace) -> int:
    variants = args.variant or None
    run_ids = evaluate.run_ablation(k=args.k, limit=args.limit, variants=variants)
    print()
    print(evaluate.report(run_ids, k=args.k))
    print()
    return 0


def cmd_status(args: argparse.Namespace) -> int:
    print("\n== recent batches ==")
    for row in db.query(
        """
        SELECT batch_id, source_key, status, rows_read, rows_written, rows_rejected,
               to_char(started_at, 'YYYY-MM-DD HH24:MI') AS started
          FROM ingest_batch ORDER BY batch_id DESC LIMIT 10
        """
    ):
        print(f"  #{row['batch_id']:<4} {row['source_key']:<10} {row['status']:<10} "
              f"read={row['rows_read']:<7} written={row['rows_written']:<7} "
              f"rejected={row['rows_rejected']:<5} {row['started']}")

    print("\n== latest quality findings ==")
    for row in db.query(
        """
        SELECT check_name, outcome, observed, threshold
          FROM data_quality_result
         WHERE batch_id = (SELECT max(batch_id) FROM data_quality_result)
         ORDER BY outcome DESC, check_name
        """
    ):
        marker = {"pass": "ok  ", "warn": "WARN", "fail": "FAIL"}[row["outcome"]]
        print(f"  [{marker}] {row['check_name']:<34} "
              f"observed={float(row['observed']):.3f} threshold={float(row['threshold']):.3f}")

    print("\n== serving layer ==")
    for row in db.query(
        """
        SELECT origin_type, count(*) AS documents,
               (SELECT count(*) FROM kb_chunk c
                 JOIN kb_document d2 ON d2.doc_id = c.doc_id
                WHERE d2.origin_type = d.origin_type) AS chunks,
               (SELECT count(*) FROM kb_chunk c
                 JOIN kb_document d2 ON d2.doc_id = c.doc_id
                WHERE d2.origin_type = d.origin_type AND c.embedding IS NOT NULL
               ) AS embedded
          FROM kb_document d GROUP BY origin_type ORDER BY 1
        """
    ):
        print(f"  {row['origin_type']:<16} documents={row['documents']:<6} "
              f"chunks={row['chunks']:<7} embedded={row['embedded']}")
    print()
    return 0


def cmd_run_all(args: argparse.Namespace) -> int:
    """Reference -> sample/real KCC -> serving -> embeddings, in order."""
    cmd_load_reference(args)
    cmd_ingest_kcc(args)
    cmd_build_serving(args)
    if not args.skip_embed:
        cmd_embed(args)
    return cmd_status(args)


# ------------------------------------------------------------------- parser

def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="krishi-pipeline", description=__doc__)
    parser.add_argument("-v", "--verbose", action="store_true")
    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("load-reference", help="Load the curated reference CSVs").set_defaults(
        func=cmd_load_reference)

    kcc = sub.add_parser("ingest-kcc", help="Kisan Call Centre queries")
    kcc.add_argument("--file", help="CSV under data/raw/ (or an absolute path)")
    kcc.add_argument("--resource-id", help="data.gov.in resource id")
    kcc.add_argument("--sample", action="store_true",
                     help="Use the built-in synthetic sample instead of real data")
    kcc.add_argument("--max-rows", type=int)
    kcc.set_defaults(func=cmd_ingest_kcc)

    prices = sub.add_parser("ingest-prices", help="Agmarknet mandi prices")
    prices.add_argument("--file")
    prices.add_argument("--resource-id")
    prices.add_argument("--max-rows", type=int)
    prices.set_defaults(func=cmd_ingest_prices)

    weather = sub.add_parser("ingest-weather", help="District daily weather")
    weather.add_argument("--days", type=int, default=90)
    weather.set_defaults(func=cmd_ingest_weather)

    advisories = sub.add_parser("ingest-advisories", help="ICAR/KVK advisory PDFs")
    advisories.add_argument("--folder", default="advisories")
    advisories.set_defaults(func=cmd_ingest_advisories)

    serving_cmd = sub.add_parser("build-serving", help="Rebuild documents and chunks")
    serving_cmd.add_argument("--kcc-limit", type=int)
    serving_cmd.set_defaults(func=cmd_build_serving)

    embed_cmd = sub.add_parser("embed", help="Embed chunks that have no vector")
    embed_cmd.add_argument("--limit", type=int)
    embed_cmd.add_argument("--batch-size", type=int, default=32)
    embed_cmd.add_argument("--skip-reindex", action="store_true")
    embed_cmd.set_defaults(func=cmd_embed)

    eval_set = sub.add_parser("build-eval-set",
                              help="Build evaluation questions from KCC ground truth")
    eval_set.add_argument("--limit", type=int, default=200)
    eval_set.add_argument("--reset", action="store_true",
                          help="Delete existing questions first")
    eval_set.set_defaults(func=cmd_build_eval_set)

    evaluate_cmd = sub.add_parser("evaluate",
                                  help="Run the ablation and print the results table")
    evaluate_cmd.add_argument("-k", type=int, default=5, help="Cut-off for recall@k")
    evaluate_cmd.add_argument("--limit", type=int, help="Cap the number of questions")
    evaluate_cmd.add_argument("--variant", action="append",
                              help="Restrict to named variants (repeatable)")
    evaluate_cmd.set_defaults(func=cmd_evaluate)

    sub.add_parser("status", help="Batches, quality findings, serving counts"
                   ).set_defaults(func=cmd_status)

    run_all = sub.add_parser("run-all", help="Everything, in order")
    run_all.add_argument("--sample", action="store_true")
    run_all.add_argument("--file")
    run_all.add_argument("--resource-id")
    run_all.add_argument("--max-rows", type=int)
    run_all.add_argument("--kcc-limit", type=int)
    run_all.add_argument("--limit", type=int)
    run_all.add_argument("--batch-size", type=int, default=32)
    run_all.add_argument("--skip-embed", action="store_true")
    run_all.add_argument("--skip-reindex", action="store_true")
    run_all.set_defaults(func=cmd_run_all)

    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    _setup_logging(args.verbose)
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
