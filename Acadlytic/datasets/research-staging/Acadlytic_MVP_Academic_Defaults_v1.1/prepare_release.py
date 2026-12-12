#!/usr/bin/env python3
"""Assemble reviewed candidate payloads into a canonical 1.0.0 release.
This script never accesses a database or creates an authorization grant.
Run only after the project owner approves the actual selected reference mappings.
"""
import argparse, hashlib, json, pathlib, re
BASE=pathlib.Path(__file__).resolve().parent

def load(p): return json.loads(p.read_text(encoding='utf-8'))
def enc(x): return (json.dumps(x,ensure_ascii=False,indent=2)+'\n').encode('utf-8')
p=argparse.ArgumentParser(description=__doc__)
p.add_argument('--course',action='append',default=[],help='Exact OU source_course_code; repeat for more courses')
p.add_argument('--all-courses',action='store_true')
p.add_argument('--include-subject-only',action='store_true')
p.add_argument('--dataset-id',required=True)
p.add_argument('--release-version',type=int,default=1)
p.add_argument('--certification-ref',required=True,help='Actual owner-approved reference; not an OU certification claim')
p.add_argument('--reviewed-reference-defaults',action='store_true',help='Confirm review of README and mapping notes')
p.add_argument('--out',required=True,type=pathlib.Path)
a=p.parse_args()
assert a.reviewed_reference_defaults,'Review the actual source and mapping notes first.'
assert a.certification_ref.strip() and a.dataset_id.strip() and a.release_version>=1
available={x.name for x in (BASE/'candidate_payloads').iterdir() if x.is_dir()}
assert not(a.all_courses and a.course),'Use either --all-courses or --course.'
selected=sorted(available if a.all_courses else set(a.course))
assert set(selected)<=available, f'Unknown candidate: {set(selected)-available}'
assert selected or a.include_subject_only,'Nothing selected.'
assert not a.out.exists(),'Output directory must not already exist.'
folders=[BASE/'candidate_payloads'/c for c in selected]
if a.include_subject_only: folders.append(BASE/'subject_only_candidate')
university=load(folders[0]/'university.json');sources={};subjects={};files={}
for d in folders:
    assert load(d/'university.json')==university,'University conflict.'
    for s in load(d/'sources.json')['sources']:
        key=s['sourceId'];assert key not in sources or sources[key]==s, f'Source conflict: {key}';sources[key]=s
    for s in load(d/'subjects.json')['subjects']:
        key=(s['officialCode'].casefold(),s['contextKey'].casefold())
        if key in subjects:
            old=subjects[key];assert {k:v for k,v in old.items() if k!='sourceRefs'}=={k:v for k,v in s.items() if k!='sourceRefs'}, f'Subject conflict: {key}'
            old['sourceRefs']=sorted(set(old['sourceRefs']+s['sourceRefs']))
        else: subjects[key]=s
    for f in sorted((d/'curricula').glob('*/*.json')):
        rel=f.relative_to(d).as_posix();assert rel not in files;files[rel]=enc(load(f))
files['university.json']=enc(university)
files['sources.json']=enc({'schemaVersion':'1.0.0','universityCode':'OU','sources':[sources[k] for k in sorted(sources)]})
files['subjects.json']=enc({'schemaVersion':'1.0.0','universityCode':'OU','subjects':[subjects[k] for k in sorted(subjects)]})
for rel in files:
    assert all(re.fullmatch(r'[A-Za-z0-9_.-]+',part) and part not in ('.','..') for part in rel.split('/'))
manifest={'schemaVersion':'1.0.0','datasetId':a.dataset_id,'releaseVersion':a.release_version,'academicCertificationRef':a.certification_ref.strip(),'universityCode':'OU','releaseType':'CURRICULUM_FULL' if selected else 'SUBJECT_CATALOG','status':'CANONICAL_READY','synthetic':False,'includedFiles':sorted(files),'checksums':{k:hashlib.sha256(files[k]).hexdigest() for k in sorted(files)}}
a.out.mkdir(parents=True)
for rel,content in files.items():
    f=a.out/rel;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(content)
(a.out/'manifest.json').write_bytes(enc(manifest))
for rel,h in manifest['checksums'].items():assert hashlib.sha256((a.out/rel).read_bytes()).hexdigest()==h
print(f'Prepared {a.out}: {len(selected)} curricula, {len(subjects)} subjects, {len(files)} verified payload hashes. No DB writes. Java importer validation and signed execution authorization still required.')
