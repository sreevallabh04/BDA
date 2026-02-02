## Big Data Analytics Assignment — IMDb Top Rated Movies

This folder contains:
- `python/` — Python web scraping (IMDb Top Rated Movies) → `imdb_movies.csv`
- `java/` — Java program for complete EDA on the CSV
- `report/` — LaTeX source for a single PDF report (with image placeholders)

### Ethical scraping note
This project scrapes only publicly available data from IMDb’s Top Rated Movies page and uses:
- a proper User-Agent header
- a short delay between requests
- a single page fetch (no aggressive crawling)

---

## Phase 1 — Python Scraper

### Files
- `python/scrape_imdb_top_movies.py`
- Output: `python/imdb_movies.csv`

### Run (Windows PowerShell)
```powershell
cd python
python -m pip install -r requirements.txt
python scrape_imdb_top_movies.py
```

---

## Phase 2 — Java EDA

### Files
- `java/src/ImdbEda.java`
- Input: `../python/imdb_movies.csv`
- Outputs: multiple intermediate CSVs written to `java/out/`

### Run (Windows PowerShell)
```powershell
cd java
javac -d bin src\ImdbEda.java
java -cp bin ImdbEda
```

---

## Phase 3 — LaTeX Report

### Files
- `report/imdb_report.tex`

### Images
Place screenshots as `1.png`, `2.png`, `3.png`, ... in the `report/` folder.

### Compile
Use any LaTeX toolchain (e.g., TeX Live / MiKTeX):
```powershell
cd report
pdflatex imdb_report.tex
pdflatex imdb_report.tex
```

