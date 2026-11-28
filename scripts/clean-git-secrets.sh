#!/usr/bin/env bash
# ============================================================================
# Script de Auditoria e Limpeza de Segredos no Git (Item 2)
# ============================================================================
set -euo pipefail

echo "1. Removendo do índice Git quaisquer ficheiros de ambiente (.env) caso estejam rastreados..."
git rm --cached -f .env .env.local .env.production src/main/resources/application-local.properties 2>/dev/null || true

echo "2. Verificando se existem segredos expostos nos ficheiros rastreados pelo Git..."
LEAKS=$(git grep -E "(Wsxhfs|ipwxunfsgrosfxdo|00ab64e230fc724ff11d94eee6cea286618fb52e1375815e1d43797e5111ef10|9c3hxxxtkdf8dc1vu45jjgq4vez7753q)" -- ':!scripts/clean-git-secrets.sh' || true)

if [ -n "$LEAKS" ]; then
  echo "[ALERTA] Foram encontrados potenciais segredos nos ficheiros rastreados:"
  echo "$LEAKS"
  exit 1
else
  echo "[OK] Nenhum segredo exposto na árvore de trabalho atual!"
fi

echo ""
echo "Nota: Para limpar commits antigos num repositório privado (não conectado ao Lovable) após rodar as chaves:"
echo "  brew install git-filter-repo"
echo "  git filter-repo --path src/main/resources/application.properties --invert-paths"
