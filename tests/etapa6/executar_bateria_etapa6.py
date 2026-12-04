#!/usr/bin/env python3
"""Gera C, compila com GCC e compara a execucao; nao confunde falhas com sucesso."""
import argparse
import json
import math
import subprocess
import sys
from pathlib import Path


def executar(cmd, entrada=''):
    return subprocess.run(cmd, input=entrada, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          encoding='utf-8', errors='replace', timeout=20)


def comparar(obtido, esperado):
    # Resultados inteiros e booleanos exatos; tolerancia apenas para reais.
    if obtido == esperado:
        return True
    if '.' in esperado or 'e' in esperado.lower():
        try:
            return math.isclose(float(obtido), float(esperado), rel_tol=1e-12, abs_tol=1e-12)
        except ValueError:
            pass
    return False


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--gcc', default='gcc')
    ap.add_argument('--java', default='java')
    ap.add_argument('--classpath', default=None)
    args = ap.parse_args()
    base = Path(__file__).resolve().parent
    raiz = base.parent.parent
    cp = args.classpath or str(raiz / 'bin')
    destino = raiz / 'resultados_geracao'
    destino.mkdir(parents=True, exist_ok=True)
    casos = json.loads((base / 'manifesto.json').read_text(encoding='utf-8'))
    falhas = 0
    for caso in casos:
        fonte = base / caso['arquivo']
        c = destino / (fonte.stem + '.c')
        exe = destino / (fonte.stem + '.exe')
        log = []
        for p in (c, exe):
            if p.exists(): p.unlink()
        def rodar(cmd, entrada=''):
            log.append('COMANDO: ' + repr(cmd))
            p = executar(cmd, entrada)
            log.append('RETORNO: {}\nSTDOUT:\n{}\nSTDERR:\n{}'.format(p.returncode, p.stdout, p.stderr))
            return p
        try:
            p = rodar([args.java, '-cp', cp, 'quinas.geracao.GeracaoMain', str(fonte), '-o', str(c)])
            if caso['etapa'] == 'geracao':
                ok = (p.returncode == caso['retorno'] and caso['diagnostico'] in p.stdout + p.stderr and not c.exists())
            else:
                assert p.returncode == 0 and p.stdout.strip() == 'RESULTADO=GERACAO_OK' and c.is_file(), 'geracao falhou'
                p = rodar([args.gcc, '-std=c11', '-O0', '-Wall', '-Wextra', '-pedantic', str(c), '-lm', '-o', str(exe)])
                assert p.returncode == 0 and exe.is_file(), 'GCC falhou'
                p = rodar([str(exe)], caso['entrada'])
                ok = (p.returncode == caso['retorno'] and comparar(p.stdout.strip(), caso['saida'])
                      and caso.get('diagnostico', '') in p.stderr)
                if caso['retorno'] == 0: ok = ok and not p.stderr.strip()
        except (OSError, subprocess.TimeoutExpired, AssertionError) as e:
            ok = False
            log.append('FALHA: ' + str(e))
        (destino / (fonte.stem + '.log')).write_text('\n\n'.join(log), encoding='utf-8')
        print('[{}] {}'.format('OK' if ok else 'FALHA', fonte.name))
        falhas += not ok
    print('{} casos: {} OK, {} falhas. Logs e C: {}'.format(len(casos), len(casos)-falhas, falhas, destino))
    return int(bool(falhas))


if __name__ == '__main__':
    sys.exit(main())
