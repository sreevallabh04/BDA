# PowerShell script to run the complete assignment workflow
# Phase 1: Python scraping
Write-Host "=== Phase 1: Python Scraping ===" -ForegroundColor Green
Set-Location python
python -m pip install -r requirements.txt --quiet
python scrape_imdb_top_movies.py
Set-Location ..

# Phase 2: Java EDA
Write-Host "`n=== Phase 2: Java EDA ===" -ForegroundColor Green
Set-Location java
if (-not (Test-Path "bin")) { New-Item -ItemType Directory -Path "bin" | Out-Null }
javac -d bin src\ImdbEda.java
java -cp bin ImdbEda
Set-Location ..

Write-Host "`n=== Complete! ===" -ForegroundColor Green
Write-Host "Next steps:" -ForegroundColor Yellow
Write-Host "1. Take screenshots and save them as 1.png, 2.png, ... in the report/ folder"
Write-Host "2. Compile the LaTeX report: cd report && pdflatex imdb_report.tex"
