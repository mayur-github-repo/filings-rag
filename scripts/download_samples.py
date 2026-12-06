#!/usr/bin/env python3
"""Download SEC 10-K filings from EDGAR into samples/.

SEC asks every client to identify itself with a User-Agent that includes a contact
email. This script reads it from the SEC_USER_AGENT environment variable, for example:

    export SEC_USER_AGENT="filings-rag-lab you@example.com"
    python3 scripts/download_samples.py                    # the 3 filings in pinned-filings.json
    python3 scripts/download_samples.py --latest AAPL TSLA # newest 10-K of any tickers

The default downloads the exact filings listed in scripts/pinned-filings.json (Apple,
Microsoft and NVIDIA, fiscal 2026). eval/questions.json was written against those
filings, so its expected facts stay true even after the companies file newer 10-Ks.

Output:
    samples/<ticker>-10k-<fiscal year>.htm   the primary 10-K document (HTML)
    samples/manifest.json                    what the app ingests

Only the Python standard library is used.
"""

import json
import os
import sys
import time
import urllib.request
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parent
SAMPLES_DIR = SCRIPTS_DIR.parent / "samples"
PINNED = SCRIPTS_DIR / "pinned-filings.json"
PAUSE_SECONDS = 0.25  # SEC allows 10 requests per second; stay well below it.


def user_agent() -> str:
    value = os.environ.get("SEC_USER_AGENT", "").strip()
    if not value or "@" not in value:
        sys.exit(
            "SEC_USER_AGENT is not set (or has no email in it).\n"
            "SEC requires a User-Agent with a contact email. Set it like this:\n"
            '  export SEC_USER_AGENT="filings-rag-lab you@example.com"\n'
        )
    return value


def get(url: str, agent: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": agent, "Accept-Encoding": "identity"})
    with urllib.request.urlopen(request, timeout=60) as response:
        body = response.read()
    time.sleep(PAUSE_SECONDS)
    return body


def ticker_index(agent: str) -> dict:
    data = json.loads(get("https://www.sec.gov/files/company_tickers.json", agent))
    return {row["ticker"].upper(): row for row in data.values()}


def latest_10k(cik: int, agent: str) -> dict:
    url = f"https://data.sec.gov/submissions/CIK{cik:010d}.json"
    recent = json.loads(get(url, agent))["filings"]["recent"]
    for i, form in enumerate(recent["form"]):
        if form == "10-K":
            return {
                "accessionNumber": recent["accessionNumber"][i],
                "filingDate": recent["filingDate"][i],
                "reportDate": recent["reportDate"][i],
                "primaryDocument": recent["primaryDocument"][i],
            }
    raise RuntimeError(f"no 10-K in the recent filings of CIK {cik}")


def download_pinned(agent: str) -> list[dict]:
    manifest = json.loads(PINNED.read_text())
    for entry in manifest:
        print(f"{entry['ticker']}: {entry['company']} 10-K for fiscal {entry['fiscalYear']}, filed {entry['filingDate']}")
        (SAMPLES_DIR / entry["file"]).write_bytes(get(entry["url"], agent))
    return manifest


def download_latest(tickers: list[str], agent: str) -> list[dict]:
    index = ticker_index(agent)
    manifest = []

    for ticker in tickers:
        row = index.get(ticker.upper())
        if row is None:
            print(f"skip {ticker}: unknown ticker")
            continue
        cik = int(row["cik_str"])
        filing = latest_10k(cik, agent)
        fiscal_year = filing["reportDate"][:4]
        accession = filing["accessionNumber"].replace("-", "")
        url = f"https://www.sec.gov/Archives/edgar/data/{cik}/{accession}/{filing['primaryDocument']}"
        file_name = f"{ticker.lower()}-10k-{fiscal_year}.htm"

        print(f"{ticker}: {row['title']} 10-K for fiscal {fiscal_year}, filed {filing['filingDate']}")
        (SAMPLES_DIR / file_name).write_bytes(get(url, agent))

        manifest.append({
            "ticker": ticker.upper(),
            "company": row["title"],
            "form": "10-K",
            "fiscalYear": fiscal_year,
            "filingDate": filing["filingDate"],
            "accessionNumber": filing["accessionNumber"],
            "url": url,
            "file": file_name,
        })
    return manifest


def main(args: list[str]) -> None:
    agent = user_agent()
    SAMPLES_DIR.mkdir(exist_ok=True)
    if args and args[0] == "--latest":
        if len(args) < 2:
            sys.exit("usage: download_samples.py --latest TICKER [TICKER ...]")
        manifest = download_latest(args[1:], agent)
    elif args:
        sys.exit("usage: download_samples.py [--latest TICKER [TICKER ...]]")
    else:
        manifest = download_pinned(agent)
    (SAMPLES_DIR / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print(f"wrote {len(manifest)} filings and samples/manifest.json")


if __name__ == "__main__":
    main(sys.argv[1:])
