#!/bin/sh
echo "=== Subir CyberClean a GitHub (proyecto completo) ==="
printf "URL del repositorio: "; read REPO
printf "Esto REEMPLAZA el contenido del repositorio. Escribe SI para continuar: "; read OK
[ "$OK" = "SI" ] || exit 0
rm -rf .git
git init && git add -A && git commit -m "CyberClean: proyecto completo" && git branch -M main && git remote add origin "$REPO" && git push -u origin main --force
