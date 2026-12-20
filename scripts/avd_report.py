"""Check raw REIGN_API 35 memory evidence before emitting a Markdown table."""
from pathlib import Path
import argparse
import json
import re
import statistics

VIEWS = {
    'OriginalHome': 'Launcher3 inicial', 'ReignLauncher': 'Início Reign',
    'ReignGames': 'Jogos', 'ReignLauncherSearch': 'Busca',
    'ReignMonitor': 'Monitor', 'ReignRoot': 'Reign Root',
    'ReignControl': 'Central', 'RestoredHome': 'Launcher3 restaurado',
}
KIB = 1024


def samples(rows):
    if len(rows) != 3:
        raise ValueError('Três amostras por tela são necessárias')
    for row in rows:
        total = row['mem_total_kib']
        avail = row['mem_available_kib']
        if (row['schema'] != 1 or row['source'] != 'memory'
                or not all(type(row[k]) is int and row[k] >= 0
                           for k in ('mem_total_kib', 'mem_available_kib', 'mem_free_kib', 'unix_ms'))
                or not 0 < total == rows[0]['mem_total_kib']
                or avail > total or row['mem_free_kib'] > total
                or row['estimated_unavailable_kib'] != total - avail):
            raise ValueError('Amostra de memória incoerente')
        ok_use = (total - avail) * KIB <= 1_000_000_000
        ok_avail = avail * KIB >= 2_000_000_000
        if (row['target_unavailable_1gb'] is not ok_use or row['target_available_2gb'] is not ok_avail
                or row['target_both'] is not (ok_use and ok_avail)):
            raise ValueError('Metas incompatíveis com as leituras brutas')
    if not rows[0]['unix_ms'] < rows[1]['unix_ms'] < rows[2]['unix_ms']:
        raise ValueError('Relógio não crescente')
    return {k: statistics.median(row[k] for row in rows)
            for k in ('mem_total_kib', 'mem_available_kib', 'mem_free_kib', 'estimated_unavailable_kib')}


def report(folder):
    memory = folder / "memory"
    summary = [json.loads(s) for s in (memory / 'summary.jsonl').read_text().splitlines()]
    if [s['screen'] for s in summary] != list(VIEWS):
        raise ValueError('Sequência de telas incompleta')
    lines = ['| Tela | Disponível (GB) | Livre (GB) | Indisponível (GB) | PSS do app (MiB) | PSS SystemUI (MiB) | Metas simultâneas |',
             '|---|---:|---:|---:|---:|---:|---:|']
    for entry in summary:
        name = entry['screen']
        raw = [json.loads(s) for s in (memory / (name + '.jsonl')).read_text().splitlines()]
        row = samples(raw)
        if (row['mem_total_kib'] != summary[0]['mem_total_kib']
                or any(entry[k] != [r[k] for r in raw]
                       for k in ('mem_available_kib', 'estimated_unavailable_kib', 'target_both'))):
            raise ValueError('Resumo divergente em ' + name)
        pss = []
        for suffix in ('.dumpsys.txt', '.systemui.txt'):
            text = (memory / (name + suffix)).read_text()
            values = re.findall(r'\bTOTAL PSS:\s*(\d+)\s', text)
            if len(values) != 1:
                raise ValueError('PSS ausente ou ambíguo em ' + name)
            pss.append(int(values[0]))
        if pss[0] != entry['pss_kib']:
            raise ValueError('PSS diferente do resumo')
        values = [f'{row[k]*KIB/1e9:.3f}' for k in
                  ('mem_available_kib', 'mem_free_kib', 'estimated_unavailable_kib')]
        values += [f'{x/1024:.1f}' for x in pss]
        lines.append('| ' + VIEWS[name] + ' | ' + ' | '.join(values).replace('.', ',') +
                     ' | ' + str(sum(entry['target_both'])) + '/3 |')
    return '\n'.join(lines)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('evidence', type=Path)
    print(report(parser.parse_args().evidence))
