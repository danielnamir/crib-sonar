import json,sys,os
# usage: mkpush.py LIVE_JSON HISTORY_JSON OUT_JSON RUN_NAME  -- appends one history point and writes the push document
live=json.load(open(sys.argv[1])); hp=sys.argv[2]
hist=json.load(open(hp)) if os.path.exists(hp) else []
if 'run_s' in live and 'rate_spectral' in live:
    pt=[round(live['run_s'],1),live.get('rate_breaths'),live['rate_spectral'],live['range_cm']]
    if not hist or hist[-1][0]!=pt[0]: hist.append(pt)
json.dump(hist,open(hp,'w'))
live['history']=hist[-400:]; live['run_name']=sys.argv[4]
json.dump(live,open(sys.argv[3],'w'),separators=(',',':'))
print('push doc bytes',os.path.getsize(sys.argv[3]),'history points',len(hist))
