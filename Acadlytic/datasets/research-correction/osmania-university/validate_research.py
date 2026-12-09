#!/usr/bin/env python3
"""Read-only research evidence validator. Run with --root repository or --archives uploaded ZIP directory."""
import argparse,copy,hashlib,json,pathlib,zipfile,sys
from collections import Counter
OUT=pathlib.Path(__file__).resolve().parent
DISP={'MAPPABLE_AS_IS','MAPPABLE_AFTER_EVIDENCE_VERIFICATION','REQUIRES_DATA_CORRECTION','REQUIRES_MODEL_DECISION','BLOCKED_INCOMPLETE_SOURCE'}
sha=lambda b:hashlib.sha256(b).hexdigest()
def read(p):return json.loads(p.read_text(encoding='utf-8'))
class Inputs:
 def __init__(self,root,archives):self.root=root;self.archives=archives
 def bytes(self,p,name):
  folder='osmania-university' if p==0 else f'Acadlytic_OU_Research_Part{p:02}'
  if self.archives:
   with zipfile.ZipFile(self.archives/(folder+'.zip')) as z:return z.read(folder+'/'+name)
  return (self.root/'datasets'/('' if p==0 else 'research-staging')/folder/name).read_bytes()
 def json(self,p,n):return json.loads(self.bytes(p,n).decode('utf-8'))
def verify_hash(data,expected):return sha(data)==expected
def inventory(inp):
 result={}; supp={}; checks=[]
 for p in range(11):
  m=inp.json(p,'manifest.json' if p==0 else 'research-manifest.json'); h=next(m[k] for k in ('checksums','sha256','payloadSha256','files') if isinstance(m.get(k),dict));
  if not h:raise ValueError('Empty manifest')
  for f,v in h.items():
   b=inp.bytes(p,f)
   if not verify_hash(b,v):raise ValueError(f'CHECKSUM_MISMATCH {p}/{f}')
   if f.endswith('.json'):json.loads(b.decode('utf-8'))
  checks.append({'package':p,'checked':len(h)})
  if p not in range(1,10):continue
  for f in h:
   if not f.startswith('research/') or not f.endswith('.json'):continue
   d=inp.json(p,f)
   if not isinstance(d,dict):continue
   if p==8 and f.endswith('elective-options-excerpt.json'):
    supp={f'P08:{f}#/options/{i}':r for i,r in enumerate(d['options'])};continue
   # Only primary evidence sets, not auxiliary source or option registries.
   if not ('/OU-' in f or '/discipline-components/' in f or '/curriculum-evidence/' in f):continue
   if 'rows' in d:rr=[(r.get('semester'),r,f'/rows/{i}') for i,r in enumerate(d['rows'])]
   else:
    rr=[]
    for j,s in enumerate(d['semesters']):
     k='assignments' if 'assignments' in s else 'rows'
     rr.extend((s.get('semesterNumber',s.get('number')),r,f'/semesters/{j}/{k}/{i}') for i,r in enumerate(s[k]))
   for i,(sem,r,ptr) in enumerate(rr,1):
    key=f'P{p:02}:{f}#{i}';result[key]=(r,sem,ptr)
 return result,supp,checks
REQUIRED={'researchRowId','package','sourceFile','sourcePointer','sourceRefs','courseCodes','semesterNumber','originalValues','proposedMapping','primaryDisposition','secondaryBlockers','relatedFindingIds','importAllowed'}
FIELDS={'officialSubjectCode','contextKey','unitType','requirementType','isMandatoryOfficial','credits','maxMarks','passingMarks','electiveGroupReference'}
def validate(rows,expected,courses,sources,findings):
 errors=[]; seen=set()
 for r in rows:
  k=r.get('researchRowId')
  if k in seen:errors.append('DUPLICATE_ROW')
  seen.add(k)
  if k not in expected:errors.append('UNEXPECTED_ROW')
  elif (r.get('originalValues'),r.get('semesterNumber'),r.get('sourcePointer'))!=expected[k]:errors.append('SOURCE_MISMATCH')
  if not REQUIRED<=r.keys() or not isinstance(r.get('proposedMapping'),dict) or not FIELDS<=r.get('proposedMapping',{}).keys():errors.append('MISSING_FIELD')
  if not set(r.get('courseCodes',[]))<=courses:errors.append('INVALID_COURSE')
  if not r.get('sourceRefs') or not set(r['sourceRefs'])<=sources:errors.append('INVALID_SOURCE')
  if r.get('primaryDisposition') not in DISP:errors.append('INVALID_DISPOSITION')
  if not set(r.get('relatedFindingIds',[]))<=findings:errors.append('INVALID_FINDING')
  if r.get('importAllowed') is not False:errors.append('IMPORT_FLAG')
 if set(expected)-seen:errors.append('MISSING_ROW')
 return errors
def main():
 a=argparse.ArgumentParser();a.add_argument('--root',type=pathlib.Path,default=pathlib.Path.cwd());a.add_argument('--archives',type=pathlib.Path);a.add_argument('--skip-output-manifest',action='store_true',help='Only for generating initial validation report');args=a.parse_args();inp=Inputs(args.root,args.archives)
 expected,supp,checks=inventory(inp); rows=read(OUT/'consolidated-row-mapping.json')['entries']; cr=read(OUT/'course-readiness.json')['courses']; fr=read(OUT/'findings-resolution-register.json')['findings']; sr=read(OUT/'source-register.json'); c={x['code'] for x in inp.json(0,'courses.json')['courses']}; s={x['record'].get('sourceId',x['record'].get('id')) for x in sr}; f={x['findingId'] for x in fr}; reg=read((args.archives or args.root/'docs/05-phase')/'Acadlytic_Module_5.7B_Consolidated_Findings_Register_v1.2.json'); fid=set(reg['cfFindingIds']+reg['irFindingIds']+reg['rfFindingIds']); errors=validate(rows,expected,c,s,f)
 if len(expected)!=824 or len(rows)!=824:errors.append('PRIMARY_COUNT')
 actual=read(OUT/'supplementary-elective-mapping.json')['entries']; actual_s={x['researchRowId']:x['originalValues'] for x in actual}
 if len(actual)!=16 or len(supp)!=16 or actual_s!=supp:errors.append('SUPPLEMENTARY_MISMATCH')
 if len(cr)!=64 or {x['courseCode'] for x in cr}!=c:errors.append('COURSE_COVERAGE')
 if len(fr)!=177 or f!=fid or any(not x.get('sourceRecord') for x in fr):errors.append('FINDING_COVERAGE')
 # Mutate a full valid fixture and invoke the same validation function used above.
 tests={}
 def test(name,mut,expected_error):
  x=copy.deepcopy(rows);mut(x);tests[name]=expected_error in validate(x,expected,c,s,f)
 test('duplicate',lambda x:x.append(copy.deepcopy(x[0])),'DUPLICATE_ROW')
 test('missing',lambda x:x.pop(),'MISSING_ROW')
 test('unexpected',lambda x:x[0].update(researchRowId='unexpected'),'UNEXPECTED_ROW')
 test('missing_field',lambda x:x[0]['proposedMapping'].pop('credits'),'MISSING_FIELD')
 test('invalid_course',lambda x:x[0].update(courseCodes=['NOT-A-COURSE']),'INVALID_COURSE')
 test('invalid_source',lambda x:x[0].update(sourceRefs=['NOT-A-SOURCE']),'INVALID_SOURCE')
 test('invalid_disposition',lambda x:x[0].update(primaryDisposition='INVALID'),'INVALID_DISPOSITION')
 test('invalid_finding',lambda x:x[0].update(relatedFindingIds=['NOT-A-FINDING']),'INVALID_FINDING')
 # Same checksum predicate used on every manifest payload above, with mutated actual bytes.
 b=inp.bytes(0,'courses.json'); tests['checksum_mismatch']=not verify_hash(b+b' ',sha(b))
 test('source_payload_changed',lambda x:x[0]['originalValues'].update(credits=999),'SOURCE_MISMATCH')
 if not all(tests.values()):errors.append('NEGATIVE_TEST_FAILURE')
 if not args.skip_output_manifest:
  manifest=read(OUT/'correction-manifest.json')['checksums']; actual_files={str(p.relative_to(OUT)).replace('\\','/') for p in OUT.rglob('*') if p.is_file() and p.name!='correction-manifest.json' and '__pycache__' not in p.parts};
  if set(manifest)!=actual_files:errors.append('OUTPUT_INVENTORY')
  for n,h in manifest.items():
   if not (OUT/n).is_file() or not verify_hash((OUT/n).read_bytes(),h):errors.append('OUTPUT_CHECKSUM:'+n)
 report={'status':'PASS' if not errors else 'FAIL','scope':'Structural source traceability only; not academic certification','primaryRows':len(rows),'uniqueRows':len({r['researchRowId'] for r in rows}),'supplementaryRows':len(actual),'courseRecords':len(cr),'numberedFindings':len(fr),'negativeTests':tests,'inputManifests':checks,'errors':errors,'outputManifestChecked':not args.skip_output_manifest};print(json.dumps(report,indent=2));return int(bool(errors))
if __name__=='__main__':
 try:sys.exit(main())
 except Exception as exc:print(f'FAIL: {exc}',file=sys.stderr);sys.exit(1)
