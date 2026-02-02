"""
Phase 1 — Web Scraping (Python)

Scrapes IMDb Top Rated Movies:
    https://www.imdb.com/chart/top/

Extracted columns:
  Rank, Movie Title, Release Year, IMDb Rating, Number of Votes

Ethical scraping practices:
  - Single page request (no crawling)
  - Proper User-Agent header
  - Short delay before request

Output:
  imdb_movies.csv (in the same folder)
"""

from __future__ import annotations

import csv
import re
import time
from dataclasses import dataclass
from typing import Iterable

import requests
from bs4 import BeautifulSoup


IMDB_TOP_URL = "https://www.imdb.com/chart/top/"
OUTPUT_CSV = "imdb_movies.csv"


@dataclass(frozen=True)
class MovieRow:
    rank: int
    title: str
    year: int
    rating: float
    votes: int


def _clean_int(s: str) -> int:
    digits = re.sub(r"[^\d]", "", s)
    return int(digits) if digits else 0


def _clean_float(s: str) -> float:
    m = re.search(r"(\d+(?:\.\d+)?)", s)
    return float(m.group(1)) if m else 0.0


def fetch_html(url: str) -> str:
    # Small delay to be polite.
    time.sleep(1.0)

    headers = {
        "User-Agent": (
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            "AppleWebKit/537.36 (KHTML, like Gecko) "
            "Chrome/120.0 Safari/537.36 "
            "(Academic Assignment; contact: student@example.com)"
        ),
        "Accept-Language": "en-US,en;q=0.9",
    }

    resp = requests.get(url, headers=headers, timeout=30)
    resp.raise_for_status()
    return resp.text


def parse_movies(html: str) -> list[MovieRow]:
    """
    IMDb page structure can change. This parser tries:
    1. List items (li.ipc-metadata-list-summary-item) with h3/rating selectors
    2. Title links (a.ipc-title-link-wrapper) + surrounding text for rank/year/rating/votes
    3. Regex fallback on raw HTML for patterns like #1, title, year, 9.3(3.1M)
    """
    soup = BeautifulSoup(html, "lxml")
    rows = _parse_via_list_items(soup)
    if not rows:
        rows = _parse_via_title_links(soup)
    if not rows:
        rows = _parse_via_regex(html)
    rows.sort(key=lambda r: r.rank)
    return rows


def _parse_via_list_items(soup: BeautifulSoup) -> list[MovieRow]:
    """Strategy 1: li.ipc-metadata-list-summary-item with h3 and rating."""
    items = soup.select("li.ipc-metadata-list-summary-item")
    rows: list[MovieRow] = []

    for item in items:
        heading = item.select_one("h3.ipc-title__text")
        if not heading:
            continue

        heading_text = heading.get_text(strip=True)
        rank, title = 0, heading_text
        m = re.match(r"^\s*(\d+)\.\s*(.+?)\s*$", heading_text)
        if m:
            rank = int(m.group(1))
            title = m.group(2).strip()

        year = 0
        year_node = item.select_one("span.cli-title-metadata-item")
        if year_node:
            year = _clean_int(year_node.get_text(strip=True))

        rating, votes = 0.0, 0
        rating_parent = item.select_one('[data-testid="ratingGroup--imdb-rating"]')
        if rating_parent:
            aria = rating_parent.get("aria-label", "") or ""
            if aria:
                rating = _clean_float(aria)
                votes_match = re.search(r"Votes:\s*([\d,\.]+)", aria)
                if votes_match:
                    votes = _clean_int(votes_match.group(1))
            else:
                rating = _clean_float(rating_parent.get_text(" ", strip=True))
                votes_node = item.select_one('[data-testid="ratingGroup--imdb-rating"] + span')
                if votes_node:
                    votes = _clean_int(votes_node.get_text(strip=True))

        if votes == 0:
            any_votes = item.find(string=re.compile(r"Votes", re.IGNORECASE))
            if any_votes:
                votes = _clean_int(str(any_votes))

        if rank <= 0 or not title or year <= 0 or rating <= 0:
            continue
        rows.append(MovieRow(rank=rank, title=title, year=year, rating=rating, votes=votes))

    return rows


def _parse_via_title_links(soup: BeautifulSoup) -> list[MovieRow]:
    """Strategy 2: a.ipc-title-link-wrapper (chart titles) and sibling/parent for rank, year, rating."""
    rows: list[MovieRow] = []
    # Links to movie titles on the chart page
    title_links = soup.select('a.ipc-title-link-wrapper[href*="/title/tt"]')
    for idx, link in enumerate(title_links):
        href = link.get("href", "")
        if "/chart/" in href:
            continue
        title = link.get_text(strip=True) or ""
        if not title or len(title) < 2:
            continue

        rank = idx + 1
        # Navigate to parent list item to find year and rating
        parent = link.find_parent("li") or link.find_parent("div", class_=re.compile(r"ipc-metadata"))
        if not parent:
            parent = link

        year = 0
        for span in parent.select("span.cli-title-metadata-item"):
            t = span.get_text(strip=True)
            if t.isdigit() and len(t) == 4 and 1900 <= int(t) <= 2030:
                year = int(t)
                break
        if year == 0:
            year_match = re.search(r"\b(19\d{2}|20\d{2})\b", parent.get_text())
            if year_match:
                year = int(year_match.group(1))

        rating, votes = 0.0, 0
        rating_el = parent.select_one('[data-testid="ratingGroup--imdb-rating"]')
        if rating_el:
            rating = _clean_float(rating_el.get_text(" ", strip=True))
            aria = rating_el.get("aria-label", "") or ""
            if "Votes:" in aria:
                votes_match = re.search(r"Votes:\s*([\d,\.]+)", aria)
                if votes_match:
                    votes = _clean_int(votes_match.group(1))
        if rating == 0:
            r_match = re.search(r"(\d\.\d)\s*\(([\d,\.]+[KMB]?)\)", parent.get_text(" "))
            if r_match:
                rating = float(r_match.group(1))
                votes = _parse_votes_str(r_match.group(2))

        if year <= 0 or rating <= 0:
            continue
        rows.append(MovieRow(rank=rank, title=title, year=year, rating=rating, votes=votes))

    return rows


def _parse_votes_str(s: str) -> int:
    """Parse '3.1M', '963K', '2,900,000' to int."""
    s = s.strip().upper().replace(",", "")
    if s.endswith("M"):
        return int(float(s[:-1]) * 1_000_000)
    if s.endswith("K"):
        return int(float(s[:-1]) * 1_000)
    return _clean_int(s)


def _parse_via_regex(html: str) -> list[MovieRow]:
    """Strategy 3: Regex on raw HTML for rating (X.X) and votes (N) or (N.MK), then nearby title/year."""
    rows: list[MovieRow] = []
    # Prefer: #N ... title ... YYYY ... X.X(N) or X.X(N.MK)
    rank_block = re.compile(
        r"#(\d+)\s*.*?\]\s*\[?\s*#+\s*([^\n\[]+?)\s*\]?\s*.*?(\d{4})\d*h.*?(\d\.\d)\s*\(([\d,\.]+[KMB]?)\)",
        re.DOTALL | re.IGNORECASE,
    )
    for m in rank_block.finditer(html):
        rank = int(m.group(1))
        title = m.group(2).strip()
        year = int(m.group(3))
        rating = float(m.group(4))
        votes = _parse_votes_str(m.group(5))
        if title and 1900 <= year <= 2030 and 0 < rating <= 10:
            rows.append(MovieRow(rank=rank, title=title, year=year, rating=rating, votes=votes))

    if len(rows) < 100:
        # Fallback: find "X.X(N)" or "X.X(N.MK)" and look backward for title and year
        simple = re.compile(r"(\d\.\d)\s*\(([\d,\.]+[KMB]?)\)")
        seen = set()
        for m in simple.finditer(html):
            if len(rows) >= 250:
                break
            rating = float(m.group(1))
            votes = _parse_votes_str(m.group(2))
            start = max(0, m.start() - 1200)
            chunk = html[start : m.end() + 100]
            # Prefer ### Title or strong title text
            title_match = re.search(r"#+\s*([^\n\[\]<]+?)(?:\s*\]|\s*\(|\d{4})", chunk)
            if not title_match:
                title_match = re.search(r"\]\s*\[?\s*([^\n\[\]]{3,80}?)\s*\]?\s*\(https://", chunk)
            title = (title_match.group(1).strip() if title_match else "").strip()
            year_match = re.search(r"(19\d{2}|20\d{2})", chunk)
            year = int(year_match.group(1)) if year_match else 0
            key = (title, year, rating)
            if key in seen:
                continue
            if title and year and 0 < rating <= 10 and len(title) >= 2:
                seen.add(key)
                rank = len(rows) + 1
                rows.append(MovieRow(rank=rank, title=title, year=year, rating=rating, votes=votes))

    return rows


def write_csv(path: str, rows: Iterable[MovieRow]) -> None:
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["Rank", "Movie Title", "Release Year", "IMDb Rating", "Number of Votes"])
        for r in rows:
            w.writerow([r.rank, r.title, r.year, f"{r.rating:.1f}", r.votes])


def main() -> None:
    print("Fetching IMDb Top Rated Movies page...")
    html = fetch_html(IMDB_TOP_URL)

    print("Parsing movies...")
    rows = parse_movies(html)
    if not rows:
        raise RuntimeError(
            "No rows parsed. IMDb page structure may have changed or a bot protection page was returned."
        )

    write_csv(OUTPUT_CSV, rows)
    print(f"Saved {len(rows)} rows to {OUTPUT_CSV}")
    print("Done.")


if __name__ == "__main__":
    main()

