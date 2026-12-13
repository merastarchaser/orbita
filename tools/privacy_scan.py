#!/usr/bin/env python3
"""Preflight for tracked source files. Complements manual review of synthetic screenshots."""
from pathlib import Path
import os,re,subprocess,sys
ROOT=Path(__file__).resolve().parents[1]
SKIP={'.git','.gradle','build','artifacts','backups','__pycache__'}
if (ROOT/'.git').exists():
    result=subprocess.run([os.environ.get('ORBITA_GIT','git'),'ls-files','-z'],cwd=ROOT,capture_output=True,check=True)
    files=[ROOT/name for name in result.stdout.decode().split('\0') if name]
else:
    files=[p for p in ROOT.rglob('*') if p.is_file() and not set(p.relative_to(ROOT).parts)&SKIP and p.name!='local.properties']
patterns={
    'private key':rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',
    'credential token':rb'(?:gh[pousr]_[A-Za-z0-9]{24,}|github_pat_[A-Za-z0-9_]{30,})',
    'absolute user path':rb'(?:/Users/|C:\\Users\\)[A-Za-z0-9_-]+',
    'local network address':rb'\b(?:192\.168\.\d{1,3}\.\d{1,3}|10\.\d{1,3}\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01])\.\d{1,3}\.\d{1,3})\b',
}
problems=[]
for path in files:
    name=path.relative_to(ROOT).as_posix()
    if path.suffix.lower() in {'.db','.sqlite','.numbers','.jks','.keystore','.log','.pem'}:problems.append((name,'private runtime file'));continue
    if path.name=='local.properties':problems.append((name,'machine SDK configuration'));continue
    if path.suffix.lower() in {'.png','.jpg','.webp','.jar'}:continue
    content=path.read_bytes()
    for label,pattern in patterns.items():
        if re.search(pattern,content):problems.append((name,label))
if problems:
    for file,label in problems:print(f'FAIL: {file}: {label}')
    sys.exit(1)
print(f'Privacy preflight passed: {len(files)} source files; no runtime databases, credentials or local paths detected.')
