#!/usr/bin/env python3
import csv
import re
import subprocess
import sys
from pathlib import Path

base = Path(__file__).resolve().parent
raiz = base.parent.parent
logs = raiz / 'resultados_semanticos' / 'logs'
logs.mkdir(parents=True, exist_ok=True)
marcador = re.compile(r'^RESULTADO=(\w+)$', re.MULTILINE)
falhas = total = 0
with (base / 'manifesto.csv').open(encoding='utf-8', newline='') as f:
    for caso in csv.DictReader(f):
        total += 1
        alvo = base / caso['grupo'] / caso['arquivo']
        cmd = ['java', '-cp', str(raiz / 'bin'), 'quinas.semantica.SemanticaMain', str(alvo)]
        try:
            p = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                               encoding='utf-8', errors='replace', timeout=20)
            encontrados = marcador.findall(p.stdout)
            obtido = encontrados[0] if len(encontrados) == 1 else 'SEM_MARCADOR'
            ok = obtido == caso['esperado'] and p.returncode == (0 if obtido == 'SEMANTICO_OK' else 3)
            log = 'RETORNO: {}\n{}\n{}'.format(p.returncode, p.stdout, p.stderr)
        except (OSError, subprocess.TimeoutExpired) as e:
            ok = False
            obtido = 'ERRO_EXECUCAO'
            log = str(e)
        (logs / (caso['grupo'] + '_' + alvo.stem + '.log')).write_text(log, encoding='utf-8')
        if not ok:
            falhas += 1
            print('[FALHA] {}: esperado {}, obtido {}'.format(alvo.name, caso['esperado'], obtido))
print('{} casos: {} OK, {} falhas. Logs: {}'.format(total, total - falhas, falhas, logs))
sys.exit(1 if falhas else 0)
