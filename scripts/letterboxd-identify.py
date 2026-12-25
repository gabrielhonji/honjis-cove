import csv,json,pathlib,urllib.request,urllib.parse,unicodedata,re,threading,concurrent.futures
import sys,collections
if len(sys.argv)!=3:raise SystemExit('Usage: letterboxd-identify.py PREVIEW_FOLDER CONFIG_ENV_FILE')
folder=pathlib.Path(sys.argv[1]);config=pathlib.Path(sys.argv[2])
key=next(x.split('=',1)[1].strip()for x in config.read_text(encoding='utf-8-sig').splitlines()if x.startswith('TMDB_API_KEY='))
stop=threading.Event()
def request(path,params={}):
 if stop.is_set():return {}
 try:
  return json.load(urllib.request.urlopen('https://api.themoviedb.org/3'+path+'?'+urllib.parse.urlencode(dict(params,api_key=key)),timeout=15))
 except urllib.error.HTTPError as e:
  if e.code in [401,403,429]:stop.set()
  return {}
 except Exception:return {}
def norm(s):return re.sub(r'[^\w]+',' ',''.join(c for c in unicodedata.normalize('NFD',s.lower())if not unicodedata.combining(c))).strip()
def lookup(row):
 title,year=row['Title'],row['Year'];candidates=[];matched=None;reason='identity'
 for kind in ['movie','tv']:
  data=request('/search/'+kind,{'query':title,'year':year,'language':'en-US'}).get('results',[])
  exact=[x for x in data if str(x.get('release_date',x.get('first_air_date',''))).startswith(year) and any(norm(x.get(k,''))==norm(title)for k in ['title','original_title','name','original_name'])]
  exact=list({x['id']:x for x in exact}.values())
  candidates.extend(dict(id=x['id'],title=x.get('title',x.get('name','')),year=x.get('release_date',x.get('first_air_date',''))[:4],type=kind,poster=x.get('poster_path')or'')for x in exact)
  if len(exact)==1:matched=(kind,exact[0]);reason='unique_'+kind;break
  if len(exact)>1:reason='homonyms_same_year';break
  near=[x for x in data if any(norm(x.get(k,''))==norm(title)for k in ['title','original_title']) and x.get('release_date','')[:4].isdigit() and abs(int(x['release_date'][:4])-int(year))<=1]
  if kind=='movie' and len(near)==1:
   x=near[0];dates=request('/movie/'+str(x['id'])+'/release_dates').get('results',[])
   if any(d.get('release_date','').startswith(year)for country in dates for d in country.get('release_dates',[])):
    matched=(kind,x);reason='verified_regional_release_year';break
   candidates.append(dict(id=x['id'],title=x['title'],year=x['release_date'][:4],type=kind,poster=x.get('poster_path')or''));reason='release_year_differs'
 if matched:
  kind,x=matched;row.update(tmdbID=str(x['id']),MediaType=kind,PosterPath=x.get('poster_path')or'',VoteAverage=str(x.get('vote_average',0)),Match='MATCHED')
 return row,{'title':title,'year':year,'reason':reason,'candidates':candidates,'matched':bool(matched)}
all_reports=[]
for source,dest in [('watched-preview.csv','watched-definitive.csv'),('watchlist-preview.csv','watchlist-definitive.csv')]:
 if (folder/dest).exists():raise RuntimeError('Preserve existing output; no queries made for this file')
 rows=list(csv.DictReader((folder/source).open(encoding='utf-8-sig')));pending=[r for r in rows if not r['tmdbID']]
 with concurrent.futures.ThreadPoolExecutor(max_workers=3)as pool:
  for row,report in pool.map(lookup,pending):all_reports.append(report)
 for r in rows:
  r.setdefault('MediaType','movie')
  report=next((x for x in all_reports if x['title']==r['Title'] and x['year']==r['Year']),{})
  r['ImportCandidates']=json.dumps(report.get('candidates',[]),ensure_ascii=False)
  r['ImportReason']=report.get('reason','identity')
 out=folder/dest
 if out.exists():raise RuntimeError('Preserve existing output')
 with out.open('w',encoding='utf-8-sig',newline='')as f:w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
 print(dest,'matched',sum(bool(r['tmdbID'])for r in rows),'review',sum(not r['tmdbID']for r in rows))
(folder/'identity-investigation.json').write_text(json.dumps(all_reports,ensure_ascii=False),encoding='utf8')
print('Investigation:',dict(collections.Counter(r['reason'] for r in all_reports)))
