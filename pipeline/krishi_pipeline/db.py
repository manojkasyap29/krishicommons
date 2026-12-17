"""Database access: one connection helper, used by every step.

Deliberately plain psycopg rather than an ORM. The pipeline's work is bulk upserts
and set-based SQL, which an ORM only gets in the way of, and keeping the SQL visible
makes the idempotency argument checkable by eye.
"""

from __future__ import annotations

import contextlib
from collections.abc import Iterator, Sequence
from typing import Any

import psycopg
from psycopg.rows import dict_row

from .config import settings


@contextlib.contextmanager
def connect(autocommit: bool = False) -> Iterator[psycopg.Connection]:
    with psycopg.connect(settings().dsn, autocommit=autocommit) as conn:
        yield conn


def query(sql: str, params: Sequence[Any] | None = None) -> list[dict[str, Any]]:
    with connect() as conn, conn.cursor(row_factory=dict_row) as cur:
        cur.execute(sql, params)
        return cur.fetchall()


def scalar(sql: str, params: Sequence[Any] | None = None) -> Any:
    with connect() as conn, conn.cursor() as cur:
        cur.execute(sql, params)
        row = cur.fetchone()
        return None if row is None else row[0]


def execute(sql: str, params: Sequence[Any] | None = None) -> int:
    with connect() as conn, conn.cursor() as cur:
        cur.execute(sql, params)
        count = cur.rowcount
        conn.commit()
        return count
