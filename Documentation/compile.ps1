# compile.ps1
# Script to compile the LaTeX Thesis document in the current directory

$ErrorActionPreference = "Stop"

# Use latexmk if available, otherwise fall back to pdflatex + bibtex sequence
$hasLatexmk = Get-Command latexmk -ErrorAction SilentlyContinue

if ($hasLatexmk) {
    Write-Host "Compiling using latexmk..." -ForegroundColor Cyan
    latexmk -pdf -interaction=nonstopmode main.tex
} else {
    Write-Host "latexmk not found. Falling back to pdflatex + bibtex sequence..." -ForegroundColor Cyan
    Write-Host "Step 1: Running pdflatex..." -ForegroundColor Green
    pdflatex -interaction=nonstopmode main.tex
    
    Write-Host "Step 2: Running bibtex..." -ForegroundColor Green
    bibtex main
    
    Write-Host "Step 3: Running pdflatex (resolving references)..." -ForegroundColor Green
    pdflatex -interaction=nonstopmode main.tex
    
    Write-Host "Step 4: Running pdflatex (final pass)..." -ForegroundColor Green
    pdflatex -interaction=nonstopmode main.tex
}

if ($LASTEXITCODE -eq 0 -and (Test-Path main.pdf)) {
    Write-Host "Compilation completed successfully! Output: main.pdf" -ForegroundColor Green
} else {
    Write-Warning "Compilation failed or main.pdf was not generated."
}
