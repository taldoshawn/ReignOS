#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Check the LineageOS product and target_files without extracting any images."""
import argparse
import os
from pathlib import Path
import stat
import sys
from zipfile import BadZipFile, ZipFile


BOOT = 'bootanimation.zip'
DARK = 'bootanimation-dark.zip'


def check_member(archive, name, expected, symlink=False):
    path = 'PRODUCT/media/' + name
    matches = [info for info in archive.infolist() if info.filename == path]
    if len(matches) != 1:
        raise ValueError(f'{path} ausente ou duplicado em target_files')
    info = matches[0]
    kind = stat.S_IFMT(info.external_attr >> 16)
    allowed_types = (stat.S_IFLNK,) if symlink else (0, stat.S_IFREG)
    if kind not in allowed_types:
        raise ValueError(f'Tipo incorreto em target_files para {path}')
    if info.file_size != len(expected) or archive.read(info) != expected:
        raise ValueError(f'Conteúdo divergente em target_files para {path}')


def check(source, output, target_files):
    media = output / 'product/media'
    boot, dark = media / BOOT, media / DARK
    expected = source.read_bytes()
    if not expected or boot.is_symlink() or not boot.is_file() or boot.read_bytes() != expected:
        raise ValueError(f'Animação ausente ou divergente em {boot}')
    if not dark.is_symlink() or os.readlink(dark) != BOOT:
        raise ValueError(f'Link inválido em {dark}')
    if target_files is not None:
        with ZipFile(target_files) as archive:
            check_member(archive, BOOT, expected)
            check_member(archive, DARK, BOOT.encode('ascii'), symlink=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--target-files', type=Path)
    args = parser.parse_args()
    try:
        check(args.source, args.output, args.target_files)
    except (OSError, ValueError, RuntimeError, BadZipFile) as error:
        sys.exit(f'Falha ao verificar a animação de abertura: {error}')
